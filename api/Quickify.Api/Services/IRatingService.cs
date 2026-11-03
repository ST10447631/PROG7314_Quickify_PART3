using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>
/// Double-blind job ratings (UD5). Either party may rate a completed job once.
/// What the other side wrote is withheld until the caller has rated or the
/// blind window has closed.
/// </summary>
public interface IRatingService
{
    /// <summary>Customer or accepted provider rates the other after completion.</summary>
    Task<ServiceResult<RatingResponse>> SubmitAsync(string uid, Guid requestId, SubmitRatingRequest request, CancellationToken ct = default);

    /// <summary>Current rating state for the caller on this job - drives the rating screen.</summary>
    Task<ServiceResult<RatingResponse>> GetAsync(string uid, Guid requestId, CancellationToken ct = default);
}
