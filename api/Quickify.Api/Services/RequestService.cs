using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Helpers;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Service requests - the core of Quickify:
///  - creation with structured intake validation (UD1)
///  - proximity broadcasting: haversine distance against each provider's travel radius
///  - staged location disclosure: providers see the suburb only until the job is Confirmed
///  - 24-hour expiry of open requests
/// </summary>
public class RequestService : IRequestService
{
    private static readonly RequestStatus[] OpenStatuses = { RequestStatus.Requested, RequestStatus.Quoted };

    private readonly QuickifyDbContext _db;
    private readonly ICategoryService _categoryService;
    private readonly IRequestPhotoService _photos;
    private readonly ILogger<RequestService> _logger;

    public RequestService(
        QuickifyDbContext db, ICategoryService categoryService, IRequestPhotoService photos, ILogger<RequestService> logger)
    {
        _db = db;
        _categoryService = categoryService;
        _photos = photos;
        _logger = logger;
    }

    // ---------- Create ----------

    public async Task<ServiceResult<CreateServiceRequestResponse>> CreateAsync(
        string uid, CreateServiceRequestRequest request, CancellationToken ct = default)
    {
        var customer = await _db.Users.FirstOrDefaultAsync(u => u.Id == uid, ct);
        if (customer is null)
        {
            return ServiceResult<CreateServiceRequestResponse>.NotFound("User not found. Call POST /api/v1/auth/session first.");
        }

        if (customer.Role != UserRole.Customer)
        {
            return ServiceResult<CreateServiceRequestResponse>.Forbidden("Only customer accounts can create requests.");
        }

        // Location comes from the saved address, so the exact address isn't re-sent with every request
        if (customer.DefaultLatitude is null || customer.DefaultLongitude is null || string.IsNullOrWhiteSpace(customer.DefaultAddress))
        {
            return ServiceResult<CreateServiceRequestResponse>.Validation(
                "Save your address first (PUT /api/v1/users/me/address) so nearby providers can be found.");
        }

        var category = await _categoryService.GetByIdAsync(request.CategoryId.Trim().ToLowerInvariant(), ct);
        if (category is null)
        {
            return ServiceResult<CreateServiceRequestResponse>.Validation($"Unknown category '{request.CategoryId}'.");
        }

        // UD1: answers must match this category's structured questions
        var intakeError = ValidateIntake(category.IntakeQuestions, request.IntakeAnswers);
        if (intakeError is not null)
        {
            return ServiceResult<CreateServiceRequestResponse>.Validation(intakeError);
        }

        var now = DateTime.UtcNow;
        var serviceRequest = new ServiceRequest
        {
            CustomerId = uid,
            CategoryId = category.Id,
            Description = request.Description.Trim(),
            Urgency = request.Urgency!.Value,
            Status = RequestStatus.Requested,
            Suburb = customer.DefaultSuburb ?? "Unknown area",
            Latitude = customer.DefaultLatitude.Value,
            Longitude = customer.DefaultLongitude.Value,
            PreciseAddress = customer.DefaultAddress,
            AccessNotes = request.AccessNotes?.Trim(),
            CreatedAt = now,
            ExpiresAt = now.AddHours(24)
        };

        foreach (var answer in request.IntakeAnswers)
        {
            serviceRequest.IntakeResponses.Add(new IntakeResponse
            {
                QuestionKey = answer.QuestionKey.Trim(),
                AnswerValue = answer.AnswerValue.Trim()
            });
        }

        _db.ServiceRequests.Add(serviceRequest);

        // Proximity broadcasting: find eligible providers (push notifications are a POE feature -
        // for Part 2 matched providers see the request in their feed)
        var matched = await FindMatchingProvidersAsync(serviceRequest, ct);

        await _db.SaveChangesAsync(ct);

        // Privacy: log the suburb only, never the exact address
        _logger.LogInformation(
            "Request {RequestId} created by {UserId}: {CategoryId} in {Suburb}, {Urgency}; {MatchCount} providers matched",
            serviceRequest.Id, uid, category.Id, serviceRequest.Suburb, serviceRequest.Urgency, matched.Count);

        return ServiceResult<CreateServiceRequestResponse>.Ok(new CreateServiceRequestResponse(
            serviceRequest.Id, serviceRequest.Status, matched.Count, serviceRequest.ExpiresAt));
    }

    // ---------- Read ----------

    public async Task<ServiceResult<List<ServiceRequestSummaryDto>>> GetMineAsync(string uid, CancellationToken ct = default)
    {
        var customer = await _db.Users.AsNoTracking().FirstOrDefaultAsync(u => u.Id == uid, ct);
        if (customer is null)
        {
            return ServiceResult<List<ServiceRequestSummaryDto>>.NotFound("User not found. Call POST /api/v1/auth/session first.");
        }

        if (customer.Role != UserRole.Customer)
        {
            return ServiceResult<List<ServiceRequestSummaryDto>>.Forbidden("Only customer accounts have requests.");
        }

        var requests = await _db.ServiceRequests
            .Include(r => r.Category)
            .Include(r => r.Quotes)
            .Where(r => r.CustomerId == uid)
            .OrderByDescending(r => r.CreatedAt)
            .ToListAsync(ct);

        await ExpireStaleAsync(requests, ct);

        var result = requests.Select(r => new ServiceRequestSummaryDto(
            r.Id,
            r.CategoryId,
            r.Category.Name,
            r.Description,
            r.Urgency,
            r.Status,
            r.Suburb,
            CountActiveQuotes(r),
            r.CreatedAt,
            r.ExpiresAt)).ToList();

        _logger.LogInformation("Returned {Count} requests for customer {UserId}", result.Count, uid);
        return ServiceResult<List<ServiceRequestSummaryDto>>.Ok(result);
    }

    public async Task<ServiceResult<ServiceRequestDetailDto>> GetByIdAsync(string uid, Guid requestId, CancellationToken ct = default)
    {
        const string notFound = "Request not found.";

        var request = await _db.ServiceRequests
            .Include(r => r.Category)
            .Include(r => r.Customer)
            .Include(r => r.IntakeResponses)
            .Include(r => r.Quotes)
            .FirstOrDefaultAsync(r => r.Id == requestId, ct);

        if (request is null)
        {
            return ServiceResult<ServiceRequestDetailDto>.NotFound(notFound);
        }

        var viewer = await _db.Users
            .Include(u => u.ProviderProfile!)
                .ThenInclude(p => p.Categories)
            .FirstOrDefaultAsync(u => u.Id == uid, ct);

        if (viewer is null)
        {
            return ServiceResult<ServiceRequestDetailDto>.NotFound(notFound);
        }

        await ExpireStaleAsync(new[] { request }, ct);

        // ---- Who is allowed to see this request? ----
        var isOwner = request.CustomerId == uid;
        var providerProfile = viewer.Role == UserRole.Provider ? viewer.ProviderProfile : null;
        var hasQuoted = request.Quotes.Any(q => q.ProviderId == uid && q.Status != QuoteStatus.Withdrawn);
        var offersCategory = providerProfile?.Categories.Any(pc =>
            pc.CategoryId == request.CategoryId && pc.Status == ProviderCategoryStatus.Active) ?? false;
        var isOpen = OpenStatuses.Contains(request.Status);

        var canView = isOwner || (providerProfile is not null && (hasQuoted || (offersCategory && isOpen)));
        if (!canView)
        {
            // 404 rather than 403 so other users can't discover that the request exists
            _logger.LogWarning("User {UserId} denied access to request {RequestId}", uid, requestId);
            return ServiceResult<ServiceRequestDetailDto>.NotFound(notFound);
        }

        // ---- Staged disclosure ----
        var acceptedQuote = request.AcceptedQuoteId is null
            ? null
            : request.Quotes.FirstOrDefault(q => q.Id == request.AcceptedQuoteId);
        var isAcceptedProvider = acceptedQuote?.ProviderId == uid;
        var jobConfirmed = request.Status is RequestStatus.Confirmed or RequestStatus.EnRoute or RequestStatus.Completed;
        var disclosed = isOwner || (isAcceptedProvider && jobConfirmed);

        double? distanceKm = null;
        if (!isOwner && providerProfile is not null)
        {
            distanceKm = Math.Round(GeoMath.DistanceKm(
                request.Latitude, request.Longitude,
                providerProfile.BaseLatitude, providerProfile.BaseLongitude), 1);
        }

        // Show each answer with its question text
        var category = await _categoryService.GetByIdAsync(request.CategoryId, ct);
        var labels = category?.IntakeQuestions.ToDictionary(q => q.Key, q => q.Label) ?? new Dictionary<string, string>();
        var answers = request.IntakeResponses
            .Select(i => new IntakeAnswerDto(i.QuestionKey, labels.GetValueOrDefault(i.QuestionKey, i.QuestionKey), i.AnswerValue))
            .ToList();


        // Reached only after the canView check above, so links are never built for someone who can't see the request
        var photoUrls = await _photos.GetReadUrlsAsync(request.Id, ct);

        _logger.LogInformation("Request {RequestId} viewed by {UserId} (owner={IsOwner}, disclosed={Disclosed})",
            requestId, uid, isOwner, disclosed);

        return ServiceResult<ServiceRequestDetailDto>.Ok(new ServiceRequestDetailDto(
            request.Id,
            request.CategoryId,
            request.Category.Name,
            request.Description,
            request.Urgency,
            request.Status,
            request.Suburb,
            distanceKm,
            answers,
            CountActiveQuotes(request),
            request.CreatedAt,
            request.ExpiresAt,
            request.ConfirmedCalloutTime,
            request.Customer.DisplayName.Split(' ')[0],
            disclosed,
            disclosed ? request.PreciseAddress : null,
            disclosed ? request.AccessNotes : null,
            disclosed && !isOwner ? request.Customer.Phone : null,
            photoUrls));
    }

    // ---------- Helpers ----------

    /// <summary>
    /// Providers in the request's category who are available, verified for that category,
    /// have set up a base location, and are within their own travel radius (haversine).
    /// Distance is computed in-process, as described in the Part 1 design.
    /// </summary>
    private async Task<List<(string ProviderId, double DistanceKm)>> FindMatchingProvidersAsync(
        ServiceRequest request, CancellationToken ct)
    {
        var candidates = await _db.ProviderCategories
            .AsNoTracking()
            .Where(pc => pc.CategoryId == request.CategoryId
                         && pc.Status == ProviderCategoryStatus.Active
                         && pc.Provider.IsAvailable
                         && pc.ProviderId != request.CustomerId
                         && (pc.Provider.BaseLatitude != 0 || pc.Provider.BaseLongitude != 0))
            .Select(pc => new
            {
                pc.ProviderId,
                pc.Provider.BaseLatitude,
                pc.Provider.BaseLongitude,
                pc.Provider.ServiceRadiusKm
            })
            .ToListAsync(ct);

        return candidates
            .Select(c => new
            {
                c.ProviderId,
                Distance = GeoMath.DistanceKm(request.Latitude, request.Longitude, c.BaseLatitude, c.BaseLongitude),
                c.ServiceRadiusKm
            })
            .Where(c => c.Distance <= c.ServiceRadiusKm)
            .OrderBy(c => c.Distance)
            .Select(c => (c.ProviderId, c.Distance))
            .ToList();
    }

    /// <summary>
    /// Checks answers against the category's questions: known keys, no duplicates,
    /// yes/no and select values valid, all required questions answered. Returns an error message or null.
    /// </summary>
    private static string? ValidateIntake(List<IntakeQuestionDto> questions, List<IntakeAnswerRequest> answers)
    {
        var byKey = questions.ToDictionary(q => q.Key);

        if (answers.GroupBy(a => a.QuestionKey).Any(g => g.Count() > 1))
        {
            return "Each question can only be answered once.";
        }

        foreach (var answer in answers)
        {
            if (!byKey.TryGetValue(answer.QuestionKey, out var question))
            {
                return $"Unknown question '{answer.QuestionKey}' for this category.";
            }

            var value = answer.AnswerValue.Trim();

            if (question.Type == "yesno" &&
                !value.Equals("yes", StringComparison.OrdinalIgnoreCase) &&
                !value.Equals("no", StringComparison.OrdinalIgnoreCase))
            {
                return $"'{question.Label}' must be answered yes or no.";
            }

            if (question.Type == "select" &&
                (question.Options is null || !question.Options.Contains(value, StringComparer.OrdinalIgnoreCase)))
            {
                return $"'{question.Label}' must be one of: {string.Join(", ", question.Options ?? new List<string>())}.";
            }
        }

        var missing = questions.FirstOrDefault(q => q.Required && answers.All(a => a.QuestionKey != q.Key));
        return missing is null ? null : $"Please answer: {missing.Label}";
    }

    /// <summary>Marks open requests past their 24-hour expiry as Expired.</summary>
    private async Task ExpireStaleAsync(IEnumerable<ServiceRequest> requests, CancellationToken ct)
    {
        var now = DateTime.UtcNow;
        var stale = requests.Where(r => OpenStatuses.Contains(r.Status) && r.ExpiresAt < now).ToList();
        if (stale.Count == 0) return;

        foreach (var r in stale) r.Status = RequestStatus.Expired;
        await _db.SaveChangesAsync(ct);
        _logger.LogInformation("Expired {Count} stale requests", stale.Count);
    }

    /// <summary>Quotes still in play (not withdrawn or rejected).</summary>
    private static int CountActiveQuotes(ServiceRequest r) =>
        r.Quotes.Count(q => q.Status is QuoteStatus.Pending or QuoteStatus.Accepted);
}