using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Structured Quoting (UD2): providers quote on requests, customers compare and accept one.
/// All business rules (5-quote cap, one quote per provider, category/radius checks) live in QuoteService.
/// </summary>
[Route("api/v1")]
[Authorize]
public class QuotesController : ApiControllerBase
{
    private readonly IQuoteService _quoteService;
    private readonly ILogger<QuotesController> _logger;

    public QuotesController(IQuoteService quoteService, ILogger<QuotesController> logger)
    {
        _quoteService = quoteService;
        _logger = logger;
    }

    /// <summary>POST /api/v1/requests/{requestId}/quotes - provider sends a quote.</summary>
    [HttpPost("requests/{requestId:guid}/quotes")]
    [ProducesResponseType(typeof(QuoteDto), StatusCodes.Status201Created)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Submit(Guid requestId, [FromBody] SubmitQuoteRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/quotes by {UserId}", requestId, uid);

        var result = await _quoteService.SubmitAsync(uid, requestId, request, ct);

        return result.IsSuccess
            ? Created($"/api/v1/requests/{requestId}/quotes", result.Value)
            : ToActionResult(result);
    }

    /// <summary>GET /api/v1/requests/{requestId}/quotes - customer sees all quotes; provider sees their own.</summary>
    [HttpGet("requests/{requestId:guid}/quotes")]
    [ProducesResponseType(typeof(List<QuoteDto>), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    public async Task<IActionResult> List(Guid requestId, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /requests/{RequestId}/quotes by {UserId}", requestId, uid);
        return ToActionResult(await _quoteService.ListAsync(uid, requestId, ct));
    }

    /// <summary>DELETE /api/v1/quotes/{quoteId} - provider withdraws a pending quote.</summary>
    [HttpDelete("quotes/{quoteId:guid}")]
    [ProducesResponseType(typeof(QuoteDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Withdraw(Guid quoteId, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("DELETE /quotes/{QuoteId} by {UserId}", quoteId, uid);
        return ToActionResult(await _quoteService.WithdrawAsync(uid, quoteId, ct));
    }

    /// <summary>POST /api/v1/requests/{requestId}/accept - customer accepts one quote; others are rejected.</summary>
    [HttpPost("requests/{requestId:guid}/accept")]
    [ProducesResponseType(typeof(AcceptQuoteResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> Accept(Guid requestId, [FromBody] AcceptQuoteRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /requests/{RequestId}/accept (quote {QuoteId}) by {UserId}", requestId, request.QuoteId, uid);
        return ToActionResult(await _quoteService.AcceptAsync(uid, requestId, request, ct));
    }
}