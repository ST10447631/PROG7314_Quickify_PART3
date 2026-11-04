using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Reliability Tiers (UD4). A provider's Bronze/Silver/Gold badge is earned from
/// their own record - how fast they quote, how many won jobs they finish, how often
/// they cancel, and what customers rate them - and is recalculated whenever a job
/// of theirs ends.
/// </summary>
public interface IReliabilityService
{
    /// <summary>
    /// Recomputes one provider's tier, completed-job count and standing from their
    /// history, and saves the result. Called after a job completes or is cancelled.
    /// </summary>
    Task<ReliabilityTier> RecalculateAsync(string providerId, CancellationToken ct = default);
}
