using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>Customer photos on a request. Viewing happens through GET /requests/{id} (short-lived links).</summary>
[Route("api/v1/requests/{requestId:guid}/photos")]
[Authorize]
public class RequestPhotosController : ApiControllerBase
{
    private readonly IRequestPhotoService _photoService;
    private readonly ILogger<RequestPhotosController> _logger;

    public RequestPhotosController(IRequestPhotoService photoService, ILogger<RequestPhotosController> logger)
    {
        _photoService = photoService;
        _logger = logger;
    }

    /// <summary>POST /api/v1/requests/{requestId}/photos - multipart: file (JPG/PNG, max 5 MB, max 3 per request).</summary>
    [HttpPost]
    [Consumes("multipart/form-data")]
    // 6 MB cap: a 5-6 MB file still gets our friendly 400, anything bigger is cut off with 413
    [RequestSizeLimit(6 * 1024 * 1024)]
    [ProducesResponseType(typeof(RequestPhotoDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Upload(Guid requestId, [FromForm] UploadPhotoRequest form, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/photos by {UserId}", requestId, uid);
        return ToActionResult(await _photoService.UploadAsync(uid, requestId, form.File!, ct));
    }
}