using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>The provider's "Nearby requests" job feed (provider home screen).</summary>
[Route("api/v1/provider")]
[Authorize]
public class ProviderFeedController : ApiControllerBase
{
    private readonly IProviderFeedService _feedService;
    private readonly ILogger<ProviderFeedController> _logger;

    public ProviderFeedController(IProviderFeedService feedService, ILogger<ProviderFeedController> logger)
    {
        _feedService = feedService;
        _logger = logger;
    }

    /// <summary>GET /api/v1/provider/feed - open requests nearby in the provider's categories.</summary>
    [HttpGet("feed")]
    [ProducesResponseType(typeof(List<FeedItemDto>), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    public async Task<IActionResult> GetFeed(CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /provider/feed for {UserId}", uid);
        return ToActionResult(await _feedService.GetFeedAsync(uid, ct));
    }
}