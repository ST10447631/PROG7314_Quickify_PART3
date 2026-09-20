using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Job lifecycle transitions (UD3): confirm a time, go en route, complete or cancel.
/// Confirming a time is the point at which address and contact details are disclosed.
/// </summary>
[Route("api/v1/requests/{requestId:guid}")]
[Authorize]
public class LifecycleController : ApiControllerBase
{
    private readonly ILifecycleService _lifecycleService;
    private readonly ILogger<LifecycleController> _logger;

    public LifecycleController(ILifecycleService lifecycleService, ILogger<LifecycleController> logger)
    {
        _lifecycleService = lifecycleService;
        _logger = logger;
    }

    /// <summary>POST /api/v1/requests/{id}/confirm-time - customer confirms the callout time.</summary>
    [HttpPost("confirm-time")]
    [ProducesResponseType(typeof(LifecycleResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> ConfirmTime(Guid requestId, [FromBody] ConfirmTimeRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/confirm-time by {UserId}", requestId, uid);
        return ToActionResult(await _lifecycleService.ConfirmTimeAsync(uid, requestId, request, ct));
    }

    /// <summary>POST /api/v1/requests/{id}/en-route - accepted provider is on the way.</summary>
    [HttpPost("en-route")]
    [ProducesResponseType(typeof(LifecycleResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> EnRoute(Guid requestId, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/en-route by {UserId}", requestId, uid);
        return ToActionResult(await _lifecycleService.SetEnRouteAsync(uid, requestId, ct));
    }

    /// <summary>POST /api/v1/requests/{id}/complete - accepted provider marks the job done.</summary>
    [HttpPost("complete")]
    [ProducesResponseType(typeof(LifecycleResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Complete(Guid requestId, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/complete by {UserId}", requestId, uid);
        return ToActionResult(await _lifecycleService.CompleteAsync(uid, requestId, ct));
    }

    /// <summary>POST /api/v1/requests/{id}/cancel - customer or accepted provider cancels.</summary>
    [HttpPost("cancel")]
    [ProducesResponseType(typeof(LifecycleResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Cancel(Guid requestId, [FromBody] CancelRequestRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/cancel by {UserId}: {Reason}", requestId, uid, request.Reason);
        return ToActionResult(await _lifecycleService.CancelAsync(uid, requestId, request, ct));
    }
}
