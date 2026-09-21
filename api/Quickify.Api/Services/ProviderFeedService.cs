using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Helpers;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Provider job views:
///  - Feed: open requests in the provider's verified categories and travel radius (haversine),
///    suburb + approximate location only.
///  - My jobs: requests where the provider's quote was accepted, with the exact address and
///    customer phone released only once the customer has confirmed the callout time.
/// </summary>
public class ProviderFeedService : IProviderFeedService
{
    private const int PreviewLength = 90;

    private readonly QuickifyDbContext _db;
    private readonly ILogger<ProviderFeedService> _logger;

    public ProviderFeedService(QuickifyDbContext db, ILogger<ProviderFeedService> logger)
    {
        _db = db;
        _logger = logger;
    }

    // ---------- Feed ----------

    public async Task<ServiceResult<List<FeedItemDto>>> GetFeedAsync(string uid, CancellationToken ct = default)
    {
        var provider = await _db.Users
            .AsNoTracking()
            .Include(u => u.ProviderProfile!)
                .ThenInclude(p => p.Categories)
            .FirstOrDefaultAsync(u => u.Id == uid, ct);

        if (provider is null)
        {
            return ServiceResult<List<FeedItemDto>>.NotFound("User not found. Call POST /api/v1/auth/session first.");
        }

        if (provider.Role != UserRole.Provider || provider.ProviderProfile is null)
        {
            return ServiceResult<List<FeedItemDto>>.Forbidden("Only provider accounts have a job feed.");
        }

        var profile = provider.ProviderProfile;

        // Base location not set yet = onboarding incomplete
        if (profile.BaseLatitude == 0 && profile.BaseLongitude == 0)
        {
            return ServiceResult<List<FeedItemDto>>.Validation(
                "Complete your provider profile (base address and categories) to see nearby jobs.");
        }

        var activeCategoryIds = profile.Categories
            .Where(pc => pc.Status == ProviderCategoryStatus.Active)
            .Select(pc => pc.CategoryId)
            .ToList();

        var now = DateTime.UtcNow;

        // Database filter: open, unexpired, in the provider's categories, not their own
        var candidates = await _db.ServiceRequests
            .AsNoTracking()
            .Include(r => r.Category)
            .Include(r => r.Quotes)
            .Where(r => (r.Status == RequestStatus.Requested || r.Status == RequestStatus.Quoted)
                        && r.ExpiresAt > now
                        && activeCategoryIds.Contains(r.CategoryId)
                        && r.CustomerId != uid)
            .ToListAsync(ct);

        // In-process filter: haversine distance within the provider's radius
        var feed = candidates
            .Select(r => new
            {
                Request = r,
                Distance = GeoMath.DistanceKm(r.Latitude, r.Longitude, profile.BaseLatitude, profile.BaseLongitude)
            })
            .Where(x => x.Distance <= profile.ServiceRadiusKm)
            .OrderBy(x => x.Request.Urgency)              // Emergency, then SameDay, then Flexible
            .ThenByDescending(x => x.Request.CreatedAt)   // newest first within each urgency
            .Select(x => ToFeedItem(x.Request, x.Distance, uid))
            .ToList();

        _logger.LogInformation("Feed for provider {UserId}: {Count} nearby requests within {Radius} km",
            uid, feed.Count, profile.ServiceRadiusKm);

        return ServiceResult<List<FeedItemDto>>.Ok(feed);
    }

    // ---------- My jobs ----------

    public async Task<ServiceResult<List<ProviderJobDto>>> GetMyJobsAsync(string uid, CancellationToken ct = default)
    {
        var provider = await _db.Users.AsNoTracking().FirstOrDefaultAsync(u => u.Id == uid, ct);

        if (provider is null)
        {
            return ServiceResult<List<ProviderJobDto>>.NotFound("User not found. Call POST /api/v1/auth/session first.");
        }

        if (provider.Role != UserRole.Provider)
        {
            return ServiceResult<List<ProviderJobDto>>.Forbidden("Only provider accounts have jobs.");
        }

        // Every quote this provider won, with its request, category and customer
        var wonQuotes = await _db.Quotes
            .AsNoTracking()
            .Include(q => q.Request)
                .ThenInclude(r => r.Category)
            .Include(q => q.Request)
                .ThenInclude(r => r.Customer)
            .Where(q => q.ProviderId == uid && q.Status == QuoteStatus.Accepted)
            .ToListAsync(ct);

        var jobs = wonQuotes
            .OrderBy(q => StatusRank(q.Request.Status))                        // active jobs first
            .ThenBy(q => q.Request.ConfirmedCalloutTime ?? q.Request.CreatedAt) // soonest callout first
            .Select(ToProviderJob)
            .ToList();

        _logger.LogInformation("Returned {Count} won jobs for provider {UserId}", jobs.Count, uid);
        return ServiceResult<List<ProviderJobDto>>.Ok(jobs);
    }

    // ---------- Helpers ----------

    /// <summary>Orders jobs so the one needing action now is at the top.</summary>
    private static int StatusRank(RequestStatus status) => status switch
    {
        RequestStatus.EnRoute => 0,
        RequestStatus.Confirmed => 1,
        RequestStatus.Accepted => 2,
        RequestStatus.Completed => 3,
        _ => 4
    };

    private static ProviderJobDto ToProviderJob(Quote quote)
    {
        var r = quote.Request;

        // Staged disclosure: contact details only after the customer confirms the time
        var disclosed = r.Status is RequestStatus.Confirmed or RequestStatus.EnRoute or RequestStatus.Completed;

        return new ProviderJobDto(
            r.Id,
            quote.Id,
            r.CategoryId,
            r.Category.Name,
            r.Urgency,
            r.Status,
            r.Suburb,
            r.Description,
            quote.Amount,
            quote.ArrivalWindow,
            r.ConfirmedCalloutTime,
            r.CompletedAt,
            r.Customer.DisplayName.Split(' ')[0],
            disclosed,
            disclosed ? r.PreciseAddress : null,
            disclosed ? r.AccessNotes : null,
            disclosed ? r.Customer.Phone : null);
    }

    private static FeedItemDto ToFeedItem(ServiceRequest r, double distanceKm, string providerId)
    {
        var activeQuotes = r.Quotes.Count(q => q.Status == QuoteStatus.Pending);

        var myLatestQuote = r.Quotes
            .Where(q => q.ProviderId == providerId)
            .OrderByDescending(q => q.SubmittedAt)
            .FirstOrDefault();

        var preview = r.Description.Length > PreviewLength
            ? r.Description[..PreviewLength].TrimEnd() + "..."
            : r.Description;

        return new FeedItemDto(
            r.Id,
            r.CategoryId,
            r.Category.Name,
            r.Urgency,
            r.Status,
            r.Suburb,
            Math.Round(distanceKm, 1),
            // Rounded to 2 decimals (~1 km) - enough for a fuzzy map circle, not enough to find the house
            Math.Round(r.Latitude, 2),
            Math.Round(r.Longitude, 2),
            preview,
            activeQuotes,
            QuoteService.MaxActiveQuotes,
            activeQuotes >= QuoteService.MaxActiveQuotes,
            myLatestQuote?.Status,
            r.CreatedAt,
            r.ExpiresAt);
    }
}
