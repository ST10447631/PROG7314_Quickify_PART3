using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>Provider verification documents (UD5): upload and list the caller's own.</summary>
[Route("api/v1/provider/documents")]
[Authorize]
public class ProviderDocumentsController : ApiControllerBase
{
    private readonly IDocumentService _documentService;
    private readonly ILogger<ProviderDocumentsController> _logger;

    public ProviderDocumentsController(IDocumentService documentService, ILogger<ProviderDocumentsController> logger)
    {
        _documentService = documentService;
        _logger = logger;
    }

    /// <summary>POST /api/v1/provider/documents - multipart: file, type, categoryId (trade certificates only).</summary>
    [HttpPost]
    [Consumes("multipart/form-data")]
    // 6 MB request cap: a 5-6 MB file still gets our friendly 400, anything bigger is cut off with 413
    [RequestSizeLimit(6 * 1024 * 1024)]
    [ProducesResponseType(typeof(VerificationDocumentDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Upload([FromForm] UploadDocumentRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /provider/documents ({Type}) for {UserId}", request.Type, uid);
        return ToActionResult(await _documentService.UploadAsync(uid, request.File!, request.Type!.Value, request.CategoryId, ct));
    }

    /// <summary>GET /api/v1/provider/documents - the caller's documents and review status.</summary>
    [HttpGet]
    [ProducesResponseType(typeof(List<VerificationDocumentDto>), StatusCodes.Status200OK)]
    public async Task<IActionResult> List(CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /provider/documents for {UserId}", uid);
        return ToActionResult(await _documentService.ListMineAsync(uid, ct));
    }
}