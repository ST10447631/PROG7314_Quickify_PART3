using System.Data;
using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Helpers;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Structured Quoting (UD2). Business rules enforced here, not in the app:
///  - max 5 active (pending) quotes per request
///  - one active quote per provider per request (also enforced by a unique DB index)
///  - only providers verified for the category and within their travel radius may quote
///  - the typed Amount is authoritative
///  - accepting one quote rejects all other pending quotes
/// Submit/withdraw/accept run in a SERIALIZABLE transaction so two providers quoting at the same
/// instant can't both pass the "fewer than 5" check (race condition). A deadlock victim is retried
/// automatically by the SQL Server retrying execution strategy configured in Program.cs.
/// Reference: Microsoft, 2025. Connection Resiliency - Execution strategies and transactions.
/// Available at: https://learn.microsoft.com/ef/core/miscellaneous/connection-resiliency
/// </summary>
public class QuoteService : IQuoteService
{
    public const int MaxActiveQuotes = 5;

    private static readonly RequestStatus[] OpenStatuses = { RequestStatus.Requested, RequestStatus.Quoted };

    private readonly QuickifyDbContext _db;
    private readonly IPushNotificationService _pushService;
    private readonly ILogger<QuoteService> _logger;

    public QuoteService(QuickifyDbContext db, IPushNotificationService pushService, ILogger<QuoteService> logger)
    {
        _db = db;
        _pushService = pushService;
        _logger = logger;
    }

    // ---------- Submit ----------

    public async Task<ServiceResult<QuoteDto>> SubmitAsync(
        string uid, Guid requestId, SubmitQuoteRequest body, CancellationToken ct = default)
    {
        try
        {
            return await InSerializableTransactionAsync(async () =>
            {
                var provider = await _db.Users
                    .Include(u => u.ProviderProfile!)
                        .ThenInclude(p => p.Categories)
                    .FirstOrDefaultAsync(u => u.Id == uid, ct);

                if (provider is null)
                {
                    return ServiceResult<QuoteDto>.NotFound("User not found. Call POST /api/v1/auth/session first.");
                }

                if (provider.Role != UserRole.Provider || provider.ProviderProfile is null)
                {
                    return ServiceResult<QuoteDto>.Forbidden("Only provider accounts can send quotes.");
                }

                // Include Customer to get their FcmToken for the notification
                var request = await _db.ServiceRequests
                    .Include(r => r.Category)
                    .Include(r => r.Customer)
                    .Include(r => r.Quotes)
                    .FirstOrDefaultAsync(r => r.Id == requestId, ct);

                if (request is null)
                {
                    return ServiceResult<QuoteDto>.NotFound("Request not found.");
                }

                if (request.CustomerId == uid)
                {
                    return ServiceResult<QuoteDto>.Forbidden("You can't quote on your own request.");
                }

                if (!OpenStatuses.Contains(request.Status) || request.ExpiresAt < DateTime.UtcNow)
                {
                    return ServiceResult<QuoteDto>.Conflict("This request is no longer accepting quotes.");
                }

                var profile = provider.ProviderProfile;

                // Provider verification: only active (verified) categories can be quoted on
                var verifiedForCategory = profile.Categories.Any(pc =>
                    pc.CategoryId == request.CategoryId && pc.Status == ProviderCategoryStatus.Active);
                if (!verifiedForCategory)
                {
                    return ServiceResult<QuoteDto>.Forbidden($"You aren't verified for {request.Category.Name} requests.");
                }

                // Proximity: must be within the provider's own travel radius
                var distance = GeoMath.DistanceKm(request.Latitude, request.Longitude, profile.BaseLatitude, profile.BaseLongitude);
                if (distance > profile.ServiceRadiusKm)
                {
                    return ServiceResult<QuoteDto>.Forbidden("This request is outside your travel radius.");
                }

                // One active quote per provider
                if (request.Quotes.Any(q => q.ProviderId == uid && q.Status == QuoteStatus.Pending))
                {
                    return ServiceResult<QuoteDto>.Conflict(
                        "You've already sent a quote for this request. Withdraw it first to send a new one.");
                }

                // 5-quote cap
                var activeQuotes = request.Quotes.Count(q => q.Status == QuoteStatus.Pending);
                if (activeQuotes >= MaxActiveQuotes)
                {
                    _logger.LogInformation("Quote cap reached on request {RequestId}", requestId);
                    return ServiceResult<QuoteDto>.Conflict(
                        $"This request already has the maximum of {MaxActiveQuotes} quotes.");
                }

                var quote = new Quote
                {
                    RequestId = request.Id,
                    ProviderId = uid,
                    Amount = decimal.Round(body.Amount!.Value, 2),
                    ArrivalWindow = body.ArrivalWindow!.Value,
                    Note = body.Note?.Trim(),
                    Status = QuoteStatus.Pending,
                    SubmittedAt = DateTime.UtcNow
                };

                _db.Quotes.Add(quote);

                // Lifecycle: first quote moves the request from Requested -> Quoted
                if (request.Status == RequestStatus.Requested)
                {
                    request.Status = RequestStatus.Quoted;
                }

                await _db.SaveChangesAsync(ct);

                // Notify the customer that a new quote has arrived
                var customerToken = request.Customer.FcmToken;
                _ = _pushService.SendPushAsync(
                    customerToken,
                    "New Quote Received!",
                    $"{profile.BusinessName} quoted R{quote.Amount} for your request.",
                    requestId.ToString()
                );

                _logger.LogInformation(
                    "Provider {ProviderId} quoted R{Amount} on request {RequestId} ({Active}/{Max} slots used)",
                    uid, quote.Amount, requestId, activeQuotes + 1, MaxActiveQuotes);

                return ServiceResult<QuoteDto>.Ok(ToDto(quote, request, profile));
            }, ct);
        }
        catch (DbUpdateException ex)
        {
            // Backstop: the filtered unique index (RequestId, ProviderId) rejected a duplicate active quote
            _logger.LogWarning(ex, "Duplicate quote blocked by database for provider {ProviderId} on {RequestId}", uid, requestId);
            return ServiceResult<QuoteDto>.Conflict("You've already sent a quote for this request.");
        }
    }

    // ---------- List ----------

    public async Task<ServiceResult<List<QuoteDto>>> ListAsync(string uid, Guid requestId, CancellationToken ct = default)
    {
        var request = await _db.ServiceRequests
            .AsNoTracking()
            .Include(r => r.Category)
            .Include(r => r.Quotes)
                .ThenInclude(q => q.Provider)
                    .ThenInclude(u => u.ProviderProfile!)
                        .ThenInclude(p => p.Categories)
            .FirstOrDefaultAsync(r => r.Id == requestId, ct);

        if (request is null)
        {
            return ServiceResult<List<QuoteDto>>.NotFound("Request not found.");
        }

        IEnumerable<Quote> visible;

        if (request.CustomerId == uid)
        {
            // Customer: every quote still in play, Gold providers first, then cheapest
            visible = request.Quotes
                .Where(q => q.Status is QuoteStatus.Pending or QuoteStatus.Accepted)
                .OrderByDescending(q => q.Provider.ProviderProfile?.Tier ?? ReliabilityTier.Bronze)
                .ThenBy(q => q.Amount);
        }
        else if (request.Quotes.Any(q => q.ProviderId == uid))
        {
            // Provider: only their own quotes - never competitors' prices
            visible = request.Quotes.Where(q => q.ProviderId == uid).OrderByDescending(q => q.SubmittedAt);
        }
        else
        {
            return ServiceResult<List<QuoteDto>>.NotFound("Request not found.");
        }

        var result = visible.Select(q => ToDto(q, request, q.Provider.ProviderProfile)).ToList();

        _logger.LogInformation("Returned {Count} quotes on request {RequestId} to {UserId}", result.Count, requestId, uid);
        return ServiceResult<List<QuoteDto>>.Ok(result);
    }

    // ---------- Withdraw ----------

    public async Task<ServiceResult<QuoteDto>> WithdrawAsync(string uid, Guid quoteId, CancellationToken ct = default)
    {
        return await InSerializableTransactionAsync(async () =>
        {
            var quote = await _db.Quotes
                .Include(q => q.Request)
                    .ThenInclude(r => r.Category)
                .Include(q => q.Request)
                    .ThenInclude(r => r.Quotes)
                .Include(q => q.Provider)
                    .ThenInclude(u => u.ProviderProfile!)
                        .ThenInclude(p => p.Categories)
                .FirstOrDefaultAsync(q => q.Id == quoteId, ct);

            // Someone else's quote looks the same as a missing one
            if (quote is null || quote.ProviderId != uid)
            {
                return ServiceResult<QuoteDto>.NotFound("Quote not found.");
            }

            if (quote.Status != QuoteStatus.Pending)
            {
                return ServiceResult<QuoteDto>.Conflict("Only pending quotes can be withdrawn.");
            }

            quote.Status = QuoteStatus.Withdrawn;

            // If that was the last pending quote, the request goes back to waiting for quotes
            var request = quote.Request;
            var othersPending = request.Quotes.Any(q => q.Id != quote.Id && q.Status == QuoteStatus.Pending);
            if (request.Status == RequestStatus.Quoted && !othersPending)
            {
                request.Status = RequestStatus.Requested;
            }

            await _db.SaveChangesAsync(ct);
            _logger.LogInformation("Provider {ProviderId} withdrew quote {QuoteId} on request {RequestId}",
                uid, quoteId, request.Id);

            return ServiceResult<QuoteDto>.Ok(ToDto(quote, request, quote.Provider.ProviderProfile));
        }, ct);
    }

    // ---------- Accept ----------

    public async Task<ServiceResult<AcceptQuoteResponse>> AcceptAsync(
        string uid, Guid requestId, AcceptQuoteRequest body, CancellationToken ct = default)
    {
        return await InSerializableTransactionAsync(async () =>
        {
            var request = await _db.ServiceRequests
                .Include(r => r.Category)
                .Include(r => r.Customer)
                .Include(r => r.Quotes)
                    .ThenInclude(q => q.Provider)
                        .ThenInclude(u => u.ProviderProfile!)
                            .ThenInclude(p => p.Categories)
                .FirstOrDefaultAsync(r => r.Id == requestId, ct);

            // Only the customer who owns the request can accept
            if (request is null || request.CustomerId != uid)
            {
                return ServiceResult<AcceptQuoteResponse>.NotFound("Request not found.");
            }

            if (request.Status != RequestStatus.Quoted || request.ExpiresAt < DateTime.UtcNow)
            {
                return ServiceResult<AcceptQuoteResponse>.Conflict("Quotes can only be accepted while the request is open.");
            }

            var quote = request.Quotes.FirstOrDefault(q => q.Id == body.QuoteId);
            if (quote is null)
            {
                return ServiceResult<AcceptQuoteResponse>.NotFound("Quote not found on this request.");
            }

            if (quote.Status != QuoteStatus.Pending)
            {
                return ServiceResult<AcceptQuoteResponse>.Conflict("That quote is no longer available.");
            }

            // Accept this one, reject the rest - the job is now closed to other providers
            quote.Status = QuoteStatus.Accepted;
            var rejected = 0;
            foreach (var other in request.Quotes.Where(q => q.Id != quote.Id && q.Status == QuoteStatus.Pending))
            {
                other.Status = QuoteStatus.Rejected;
                rejected++;
            }

            request.Status = RequestStatus.Accepted;
            request.AcceptedQuoteId = quote.Id;

            await _db.SaveChangesAsync(ct);

            // Notify the provider that their quote was accepted
            var providerToken = quote.Provider.FcmToken;
            _ = _pushService.SendPushAsync(
                providerToken,
                "Quote Accepted!",
                $"The customer accepted your quote for R{quote.Amount}. Get ready to confirm a time.",
                requestId.ToString()
            );

            _logger.LogInformation(
                "Customer {UserId} accepted quote {QuoteId} (R{Amount}) on request {RequestId}; {Rejected} other quotes rejected",
                uid, quote.Id, quote.Amount, requestId, rejected);

            return ServiceResult<AcceptQuoteResponse>.Ok(new AcceptQuoteResponse(
                request.Id,
                request.Status,
                ToDto(quote, request, quote.Provider.ProviderProfile)));
        }, ct);
    }

    // ---------- Helpers ----------

    /// <summary>
    /// Runs the work in a SERIALIZABLE transaction inside EF's execution strategy
    /// (required when retry-on-failure is enabled). Commits on success, rolls back on a business-rule failure.
    /// </summary>
    private async Task<ServiceResult<T>> InSerializableTransactionAsync<T>(
        Func<Task<ServiceResult<T>>> work, CancellationToken ct)
    {
        var strategy = _db.Database.CreateExecutionStrategy();

        return await strategy.ExecuteAsync(async () =>
        {
            // Start each attempt (including retries) with a clean change tracker
            _db.ChangeTracker.Clear();

            await using var transaction = await _db.Database.BeginTransactionAsync(IsolationLevel.Serializable, ct);

            var result = await work();

            if (result.IsSuccess)
            {
                await transaction.CommitAsync(ct);
            }
            else
            {
                await transaction.RollbackAsync(ct);
            }

            return result;
        });
    }

    /// <summary>Maps a quote to its DTO with provider trust signals (tier, rating, badges, distance).</summary>
    private static QuoteDto ToDto(Quote quote, ServiceRequest request, ProviderProfile? profile)
    {
        double? distance = profile is null
            ? null
            : Math.Round(GeoMath.DistanceKm(request.Latitude, request.Longitude, profile.BaseLatitude, profile.BaseLongitude), 1);

        var badges = new List<string>();
        if (profile?.IsVerified == true)
        {
            badges.Add("Verified");
        }

        // e.g. "IOPSA" for a verified plumber on a plumbing request
        var holdsRegulatedCategory = profile?.Categories.Any(pc =>
            pc.CategoryId == request.CategoryId && pc.Status == ProviderCategoryStatus.Active) == true;
        if (request.Category.IsRegulated && request.Category.RegulatoryBody is not null && holdsRegulatedCategory)
        {
            badges.Add(request.Category.RegulatoryBody);
        }

        return new QuoteDto(
            quote.Id,
            quote.RequestId,
            quote.ProviderId,
            profile?.BusinessName ?? "Provider",
            profile?.Tier ?? ReliabilityTier.Bronze,
            profile?.RatingMean ?? 0,
            profile?.CompletedJobCount ?? 0,
            distance,
            badges,
            quote.Amount,
            quote.ArrivalWindow,
            quote.Note,
            quote.Status,
            quote.SubmittedAt);
    }
}