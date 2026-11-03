using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Double-blind job ratings (UD5).
///
/// A rating is written to the database as soon as it is submitted, but the API
/// never returns it to the person it is about until one of two things happens:
/// they have written their own rating for that job, or the blind window has
/// elapsed. That removes the incentive to wait and match - or punish - the
/// other side's score, which is the failure mode of open two-sided reviews.
///
/// A provider's public mean is recalculated from released ratings only, so a
/// score the provider cannot see yet also cannot move their average yet.
/// </summary>
public class RatingService : IRatingService
{
    /// <summary>Ratings are released unilaterally this long after the job completed.</summary>
    private const int BlindWindowDays = 14;

    private const string NotFoundMessage = "Request not found.";

    private readonly QuickifyDbContext _db;
    private readonly ILogger<RatingService> _logger;

    public RatingService(QuickifyDbContext db, ILogger<RatingService> logger)
    {
        _db = db;
        _logger = logger;
    }

    // ---------- Submit ----------

    public async Task<ServiceResult<RatingResponse>> SubmitAsync(
        string uid, Guid requestId, SubmitRatingRequest body, CancellationToken ct = default)
    {
        var request = await LoadAsync(requestId, ct);
        if (request is null) return ServiceResult<RatingResponse>.NotFound(NotFoundMessage);

        var parties = Parties(request, uid);
        if (parties is null) return ServiceResult<RatingResponse>.NotFound(NotFoundMessage);

        if (request.Status != RequestStatus.Completed)
        {
            return ServiceResult<RatingResponse>.Conflict(
                $"Only a completed job can be rated (current status: {request.Status}).");
        }

        var existing = await _db.JobRatings
            .FirstOrDefaultAsync(r => r.RequestId == requestId && r.RaterId == uid, ct);

        if (existing is not null)
        {
            return ServiceResult<RatingResponse>.Conflict("You have already rated this job.");
        }

        var rating = new JobRating
        {
            RequestId = requestId,
            RaterId = uid,
            RateeId = parties.Value.CounterpartyId,
            Stars = body.Stars!.Value,
            Review = string.IsNullOrWhiteSpace(body.Review) ? null : body.Review.Trim()
        };

        _db.JobRatings.Add(rating);
        await _db.SaveChangesAsync(ct);

        // A new rating can release the counterparty's rating too, so recalculate
        // the mean for whichever side of this job is a provider.
        await RecalculateProviderMeanAsync(parties.Value.ProviderId, ct);
        await _db.SaveChangesAsync(ct);

        _logger.LogInformation(
            "Request {RequestId} rated {Stars}/5 by {RaterRole}",
            requestId, rating.Stars, parties.Value.IsCustomer ? "customer" : "provider");

        return await BuildResponseAsync(request, uid, parties.Value, ct);
    }

    // ---------- Read ----------

    public async Task<ServiceResult<RatingResponse>> GetAsync(string uid, Guid requestId, CancellationToken ct = default)
    {
        var request = await LoadAsync(requestId, ct);
        if (request is null) return ServiceResult<RatingResponse>.NotFound(NotFoundMessage);

        var parties = Parties(request, uid);
        if (parties is null) return ServiceResult<RatingResponse>.NotFound(NotFoundMessage);

        return await BuildResponseAsync(request, uid, parties.Value, ct);
    }

    // ---------- Helpers ----------

    private readonly record struct JobParties(bool IsCustomer, string CounterpartyId, string? ProviderId, string? CounterpartyName);

    /// <summary>
    /// Works out whether the caller is the customer or the accepted provider on
    /// this job, and who they are rating. Returns null if they are neither -
    /// the controller turns that into a 404, not a 403, so an outsider cannot
    /// confirm a request id exists.
    /// </summary>
    private static JobParties? Parties(ServiceRequest request, string uid)
    {
        var acceptedQuote = request.Quotes.FirstOrDefault(q => q.Id == request.AcceptedQuoteId);
        var providerId = acceptedQuote?.ProviderId;
        if (providerId is null) return null;

        if (request.CustomerId == uid)
        {
            return new JobParties(
                IsCustomer: true,
                CounterpartyId: providerId,
                ProviderId: providerId,
                CounterpartyName: acceptedQuote!.Provider.ProviderProfile?.BusinessName);
        }

        if (providerId == uid)
        {
            return new JobParties(
                IsCustomer: false,
                CounterpartyId: request.CustomerId,
                ProviderId: providerId,
                CounterpartyName: request.Customer.DisplayName);
        }

        return null;
    }

    private async Task<ServiceRequest?> LoadAsync(Guid requestId, CancellationToken ct) =>
        await _db.ServiceRequests
            .Include(r => r.Customer)
            .Include(r => r.Quotes)
                .ThenInclude(q => q.Provider)
                    .ThenInclude(u => u.ProviderProfile)
            .FirstOrDefaultAsync(r => r.Id == requestId, ct);

    private async Task<ServiceResult<RatingResponse>> BuildResponseAsync(
        ServiceRequest request, string uid, JobParties parties, CancellationToken ct)
    {
        var ratings = await _db.JobRatings
            .Where(r => r.RequestId == request.Id)
            .ToListAsync(ct);

        var mine = ratings.FirstOrDefault(r => r.RaterId == uid);
        var theirs = ratings.FirstOrDefault(r => r.RaterId == parties.CounterpartyId);

        var released = theirs is not null && IsReleased(mine, request);

        return ServiceResult<RatingResponse>.Ok(new RatingResponse(
            request.Id,
            HasRated: mine is not null,
            Stars: mine?.Stars,
            Review: mine?.Review,
            RatedAt: mine?.CreatedAt,
            CounterpartyName: parties.CounterpartyName,
            CounterpartyVisible: released,
            CounterpartyStars: released ? theirs!.Stars : null,
            CounterpartyReview: released ? theirs!.Review : null));
    }

    /// <summary>
    /// The blind lifts once the viewer has rated, or once the window since
    /// completion has passed - so a job the other side never rates still
    /// surfaces eventually.
    /// </summary>
    private static bool IsReleased(JobRating? viewersOwnRating, ServiceRequest request)
    {
        if (viewersOwnRating is not null) return true;
        return request.CompletedAt is not null
            && request.CompletedAt.Value < DateTime.UtcNow.AddDays(-BlindWindowDays);
    }

    /// <summary>
    /// Recomputes the provider's public mean over released ratings only: a job
    /// counts once both sides have rated it, or once its blind window has passed.
    /// </summary>
    private async Task RecalculateProviderMeanAsync(string? providerId, CancellationToken ct)
    {
        if (providerId is null) return;

        var profile = await _db.ProviderProfiles.FirstOrDefaultAsync(p => p.UserId == providerId, ct);
        if (profile is null) return;

        var cutoff = DateTime.UtcNow.AddDays(-BlindWindowDays);

        var releasedStars = await _db.JobRatings
            .Where(r => r.RateeId == providerId)
            .Where(r => _db.JobRatings.Count(o => o.RequestId == r.RequestId) == 2
                        || (r.Request.CompletedAt != null && r.Request.CompletedAt < cutoff))
            .Select(r => r.Stars)
            .ToListAsync(ct);

        profile.RatingMean = releasedStars.Count == 0
            ? 0m
            : Math.Round((decimal)releasedStars.Average(), 2);

        _logger.LogInformation(
            "Provider {ProviderId} mean recalculated to {Mean} over {Count} released rating(s)",
            providerId, profile.RatingMean, releasedStars.Count);
    }
}
