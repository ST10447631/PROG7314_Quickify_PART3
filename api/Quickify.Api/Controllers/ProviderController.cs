using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Provider onboarding and availability. Only users with the Provider role can use these endpoints.
/// </summary>
[Route("api/v1/provider")]
[Authorize]
public class ProviderController : ApiControllerBase
{
    private readonly IProviderService _providerService;
    private readonly ILogger<ProviderController> _logger;

    public ProviderController(IProviderService providerService, ILogger<ProviderController> logger)
    {
        _providerService = providerService;
        _logger = logger;
    }

    /// <summary>GET /api/v1/provider/profile - the provider's business profile and categories.</summary>
    [HttpGet("profile")]
    [ProducesResponseType(typeof(ProviderProfileDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    public async Task<IActionResult> GetProfile(CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /provider/profile for {UserId}", uid);
        return ToActionResult(await _providerService.GetProfileAsync(uid, ct));
    }

    /// <summary>PUT /api/v1/provider/profile - onboarding: business details, base address, radius, categories.</summary>
    [HttpPut("profile")]
    [ProducesResponseType(typeof(ProviderProfileDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    public async Task<IActionResult> UpdateProfile([FromBody] UpdateProviderProfileRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("PUT /provider/profile for {UserId}", uid);
        return ToActionResult(await _providerService.UpdateProfileAsync(uid, request, ct));
    }

    /// <summary>PUT /api/v1/provider/availability - the "Accepting jobs" toggle.</summary>
    [HttpPut("availability")]
    [ProducesResponseType(typeof(ProviderProfileDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status403Forbidden)]
    public async Task<IActionResult> SetAvailability([FromBody] SetAvailabilityRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("PUT /provider/availability ({IsAvailable}) for {UserId}", request.IsAvailable, uid);
        return ToActionResult(await _providerService.SetAvailabilityAsync(uid, request.IsAvailable!.Value, ct));
    }
}