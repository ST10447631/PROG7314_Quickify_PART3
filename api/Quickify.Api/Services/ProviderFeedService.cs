using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Helpers;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Builds the provider's "Nearby requests" feed (proximity broadcasting, read side).
/// Filters by: open status, not expired, provider's verified categories, not their own request,
/// and haversine distance within the provider's travel radius.
/// Exact addresses are never included - only the suburb and a location rounded to ~1 km.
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

    private static FeedItemDto ToFeedItem(ServiceRequest r, double distanceKm, string providerId)
    {
        var activeQuotes = r.Quotes.Count(q => q.Status == QuoteStatus.Pending);

        var myLatestQuote = r.Quotes
            .Where(q => q.ProviderId == providerId)
            .OrderByDescending(q => q.SubmittedAt)
            .FirstOrDefault();

        var preview = r.Description.Length > PreviewLength
            ? r.Description[..PreviewLength].TrimEnd() + "…"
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