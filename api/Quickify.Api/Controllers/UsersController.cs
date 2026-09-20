using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// The signed-in user's own account: role selection, Settings and default address.
/// "me" always means the user identified by the Firebase token - users can't read or edit each other.
/// </summary>
[Route("api/v1/users")]
[Authorize]
public class UsersController : ApiControllerBase
{
    private readonly IUserService _userService;
    private readonly ILogger<UsersController> _logger;

    public UsersController(IUserService userService, ILogger<UsersController> logger)
    {
        _userService = userService;
        _logger = logger;
    }

    /// <summary>GET /api/v1/users/me - profile + settings (loads the Settings screen).</summary>
    [HttpGet("me")]
    [ProducesResponseType(typeof(UserProfileDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    public async Task<IActionResult> GetMe(CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("GET /users/me for {UserId}", uid);
        return ToActionResult(await _userService.GetProfileAsync(uid, ct));
    }

    /// <summary>PUT /api/v1/users/me - save Settings changes (send only changed fields).</summary>
    [HttpPut("me")]
    [ProducesResponseType(typeof(UserProfileDto), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    public async Task<IActionResult> UpdateMe([FromBody] UpdateProfileRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("PUT /users/me for {UserId}", uid);
        return ToActionResult(await _userService.UpdateProfileAsync(uid, request, ct));
    }

    /// <summary>PUT /api/v1/users/me/role - one-time Customer/Provider choice (Role Selection screen).</summary>
    [HttpPut("me/role")]
    [ProducesResponseType(typeof(UserProfileDto), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status409Conflict)]
    public async Task<IActionResult> SetRole([FromBody] SetRoleRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("PUT /users/me/role ({Role}) for {UserId}", request.Role, uid);
        return ToActionResult(await _userService.SetRoleAsync(uid, request.Role!.Value, ct));
    }

    /// <summary>
    /// PUT /api/v1/users/me/address - save the default address (onboarding "Where are you?" + Settings).
    /// The API geocodes it; providers only ever see the suburb until a job is confirmed.
    /// </summary>
    [HttpPut("me/address")]
    [ProducesResponseType(typeof(UserProfileDto), StatusCodes.Status200OK)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status400BadRequest)]
    [ProducesResponseType(typeof(ErrorResponse), StatusCodes.Status404NotFound)]
    public async Task<IActionResult> SetAddress([FromBody] SetAddressRequest request, CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("PUT /users/me/address for {UserId}", uid);
        return ToActionResult(await _userService.SetAddressAsync(uid, request, ct));
    }
}