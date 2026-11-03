using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Double-blind job ratings (UD5). Either party on a completed job may rate the
/// other once. What the other side wrote is withheld until the caller has rated
/// or the blind window has closed.
/// </summary>
[Route("api/v1/requests/{requestId:guid}/rating")]
[Authorize]
public class RatingsController : ApiControllerBase
{
    private readonly IRatingService _ratingService;
    private readonly ILogger<RatingsController> _logger;

    public RatingsController(IRatingService ratingService, ILogger<RatingsController> logger)
    {
        _ratingService = ratingService;
        _logger = logger;
    }

    /// <summary>GET /api/v1/requests/{id}/rating - the caller's rating state for this job.</summary>
    [HttpGet]
    [ProducesResponseType(typeof(RatingResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    public async Task<IActionResult> Get(Guid requestId, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /requests/{RequestId}/rating by {UserId}", requestId, uid);
        return ToActionResult(await _ratingService.GetAsync(uid, requestId, ct));
    }

    /// <summary>POST /api/v1/requests/{id}/rating - rate the other party once.</summary>
    [HttpPost]
    [ProducesResponseType(typeof(RatingResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Submit(Guid requestId, [FromBody] SubmitRatingRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/rating by {UserId}: {Stars} star(s)", requestId, uid, request.Stars);
        return ToActionResult(await _ratingService.SubmitAsync(uid, requestId, request, ct));
    }
}
