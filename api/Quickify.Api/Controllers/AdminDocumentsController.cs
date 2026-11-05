using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Reviewer endpoints for provider documents. Authenticated users only, and VerificationService
/// additionally checks User.IsAdmin on every call (403 otherwise). No admin UI - demoed via Swagger.
/// </summary>
[Route("api/v1/admin/documents")]
[Authorize]
public class AdminDocumentsController : ApiControllerBase
{
    private readonly IVerificationService _verificationService;
    private readonly ILogger<AdminDocumentsController> _logger;

    public AdminDocumentsController(IVerificationService verificationService, ILogger<AdminDocumentsController> logger)
    {
        _verificationService = verificationService;
        _logger = logger;
    }

    /// <summary>GET /api/v1/admin/documents/pending - documents awaiting review, each with a 15-minute view link.</summary>
    [HttpGet("pending")]
    [ProducesResponseType(typeof(List<PendingDocumentDto>), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    public async Task<IActionResult> Pending(CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /admin/documents/pending by {UserId}", uid);
        return ToActionResult(await _verificationService.ListPendingAsync(uid, ct));
    }

    /// <summary>POST /api/v1/admin/documents/{id}/approve</summary>
    [HttpPost("{id:guid}/approve")]
    [ProducesResponseType(typeof(VerificationDocumentDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Approve(Guid id, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /admin/documents/{DocumentId}/approve by {UserId}", id, uid);
        return ToActionResult(await _verificationService.ApproveAsync(uid, id, ct));
    }

    /// <summary>POST /api/v1/admin/documents/{id}/reject - body: { "reason": "..." }</summary>
    [HttpPost("{id:guid}/reject")]
    [ProducesResponseType(typeof(VerificationDocumentDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Reject(Guid id, [FromBody] RejectDocumentRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /admin/documents/{DocumentId}/reject by {UserId}", id, uid);
        return ToActionResult(await _verificationService.RejectAsync(uid, id, request.Reason, ct));
    }
}