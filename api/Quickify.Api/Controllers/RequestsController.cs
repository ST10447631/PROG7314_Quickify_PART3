using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Service requests: customers create and track them; providers can view open requests in their categories.
/// </summary>
[Route("api/v1/requests")]
[Authorize]
public class RequestsController : ApiControllerBase
{
    private readonly IRequestService _requestService;
    private readonly ILogger<RequestsController> _logger;

    public RequestsController(IRequestService requestService, ILogger<RequestsController> logger)
    {
        _requestService = requestService;
        _logger = logger;
    }

    /// <summary>POST /api/v1/requests - customer creates a request; nearby providers are matched.</summary>
    [HttpPost]
    [ProducesResponseType(typeof(CreateServiceRequestResponse), StatusCodes.Status201Created)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    public async Task<IActionResult> Create([FromBody] CreateServiceRequestRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests ({CategoryId}) by {UserId}", request.CategoryId, uid);

        var result = await _requestService.CreateAsync(uid, request, ct);

        // 201 Created with a Location header pointing at the new request
        return result.IsSuccess
            ? CreatedAtAction(nameof(GetById), new { id = result.Value!.RequestId }, result.Value)
            : ToActionResult(result);
    }

    /// <summary>GET /api/v1/requests/mine - the customer's requests (Requests tab).</summary>
    [HttpGet("mine")]
    [ProducesResponseType(typeof(List<ServiceRequestSummaryDto>), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    public async Task<IActionResult> GetMine(CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /requests/mine for {UserId}", uid);
        return ToActionResult(await _requestService.GetMineAsync(uid, ct));
    }

    /// <summary>GET /api/v1/requests/{id} - one request; address and contact details depend on job stage.</summary>
    [HttpGet("{id:guid}")]
    [ProducesResponseType(typeof(ServiceRequestDetailDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    public async Task<IActionResult> GetById(Guid id, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /requests/{RequestId} by {UserId}", id, uid);
        return ToActionResult(await _requestService.GetByIdAsync(uid, id, ct));
    }
}