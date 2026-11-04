using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Reliability Tiers (UD4).
///
/// The research behind Quickify found the same weakness in Snupit, Kandua and
/// HomeFixer: a customer cannot tell a dependable tradesperson from an unreliable
/// one until someone is standing at the door. A tier is this app's answer - a badge
/// that cannot be bought, only earned, computed from four things the system already
/// records:
///
///   response time    how quickly the provider quotes after a job is broadcast
///   completion rate  of the jobs they won, how many they actually finished
///   cancellations    jobs they abandoned after winning them
///   rating           the double-blind stars from both sides of a completed job
///
/// Thresholds are constants rather than literals so they can be tuned as the
/// marketplace matures - the numbers that suit a young platform with few jobs are
/// not the numbers that suit a busy one.
/// </summary>
public class ReliabilityService : IReliabilityService
{
    // ---------- Silver ----------
    public const int SilverMinCompletedJobs = 2;
    public const double SilverMinCompletionRate = 0.75;
    public const double SilverMaxMedianResponseMinutes = 120;
    public const decimal SilverMinRating = 3.5m;

    // ---------- Gold ----------
    public const int GoldMinCompletedJobs = 5;
    public const double GoldMinCompletionRate = 0.90;
    public const double GoldMaxMedianResponseMinutes = 60;
    public const decimal GoldMinRating = 4.5m;

    private readonly QuickifyDbContext _db;
    private readonly ILogger<ReliabilityService> _logger;

    public ReliabilityService(QuickifyDbContext db, ILogger<ReliabilityService> logger)
    {
        _db = db;
        _logger = logger;
    }

    public async Task<ReliabilityTier> RecalculateAsync(string providerId, CancellationToken ct = default)
    {
        var profile = await _db.ProviderProfiles.FirstOrDefaultAsync(p => p.UserId == providerId, ct);
        if (profile is null) return ReliabilityTier.Bronze;

        // ---------- Jobs this provider won ----------
        var wonJobs = await _db.Quotes
            .Where(q => q.ProviderId == providerId && q.Status == QuoteStatus.Accepted)
            .Select(q => new { q.Request.Status, q.Request.CancelledBy })
            .ToListAsync(ct);

        var completed = wonJobs.Count(j => j.Status == RequestStatus.Completed);

        // Only cancellations the provider caused count against them. A customer
        // changing their mind is not a reliability signal about the provider.
        var abandoned = wonJobs.Count(j => j.Status == RequestStatus.Cancelled && j.CancelledBy == providerId);

        var finished = completed + abandoned;
        var completionRate = finished == 0 ? 1.0 : (double)completed / finished;

        // ---------- How fast they respond ----------
        // Every quote they have ever sent, not just the winning ones: responsiveness
        // is about turning up to the auction, not about winning it.
        var quoteTimings = await _db.Quotes
            .Where(q => q.ProviderId == providerId)
            .Select(q => new { q.SubmittedAt, RequestCreatedAt = q.Request.CreatedAt })
            .ToListAsync(ct);

        var responseMinutes = quoteTimings
            .Select(t => (t.SubmittedAt - t.RequestCreatedAt).TotalMinutes)
            .Where(minutes => minutes >= 0)
            .ToList();

        // Median, not mean: one job quoted a day late should not sink an otherwise
        // fast provider, and one instant quote should not rescue a slow one.
        var medianResponse = Median(responseMinutes);

        // ---------- Decide ----------
        var tier = Evaluate(completed, completionRate, medianResponse, profile.RatingMean);

        profile.CompletedJobCount = completed;
        profile.Tier = tier;

        await _db.SaveChangesAsync(ct);

        _logger.LogInformation(
            "Provider {ProviderId} is {Tier}: {Completed} completed, {Abandoned} abandoned, " +
            "{CompletionRate:P0} completion, median response {Median} min, rating {Rating}",
            providerId, tier, completed, abandoned, completionRate,
            medianResponse?.ToString("F0") ?? "n/a", profile.RatingMean);

        return tier;
    }

    /// <summary>
    /// The tier rules, as a pure function so they can be tested without a database.
    ///
    /// A provider with no released ratings yet can still reach Silver - a new joiner
    /// doing good work should not be stuck at Bronze waiting for someone to rate
    /// them. Gold requires a real rating, because Gold is a claim about quality and
    /// not just about turning up.
    /// </summary>
    public static ReliabilityTier Evaluate(
        int completedJobs,
        double completionRate,
        double? medianResponseMinutes,
        decimal ratingMean)
    {
        var isRated = ratingMean > 0;

        var gold = completedJobs >= GoldMinCompletedJobs
                   && completionRate >= GoldMinCompletionRate
                   && medianResponseMinutes is not null
                   && medianResponseMinutes <= GoldMaxMedianResponseMinutes
                   && isRated
                   && ratingMean >= GoldMinRating;

        if (gold) return ReliabilityTier.Gold;

        var silver = completedJobs >= SilverMinCompletedJobs
                     && completionRate >= SilverMinCompletionRate
                     && medianResponseMinutes is not null
                     && medianResponseMinutes <= SilverMaxMedianResponseMinutes
                     && (!isRated || ratingMean >= SilverMinRating);

        return silver ? ReliabilityTier.Silver : ReliabilityTier.Bronze;
    }

    /// <summary>Median of a sample; null when there is nothing to measure.</summary>
    public static double? Median(IReadOnlyCollection<double> values)
    {
        if (values.Count == 0) return null;

        var sorted = values.OrderBy(v => v).ToList();
        var middle = sorted.Count / 2;

        return sorted.Count % 2 == 1
            ? sorted[middle]
            : (sorted[middle - 1] + sorted[middle]) / 2.0;
    }
}
