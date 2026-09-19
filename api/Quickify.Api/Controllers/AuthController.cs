using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Auth;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Session start. The app calls this straight after Firebase sign-in (Google SSO)
/// with the Firebase ID token as a Bearer token.
/// </summary>
[ApiController]
[Route("api/v1/auth")]
[Authorize]
[Produces("application/json")]
public class AuthController : ControllerBase
{
    private readonly IUserService _userService;
    private readonly ILogger<AuthController> _logger;

    public AuthController(IUserService userService, ILogger<AuthController> logger)
    {
        _userService = userService;
        _logger = logger;
    }

    /// <summary>
    /// POST /api/v1/auth/session - validates the Firebase token and creates the user on first sign-in.
    /// Returns whether the user still needs to pick a role (Customer / Provider).
    /// </summary>
    [HttpPost("session")]
    [ProducesResponseType(typeof(SessionResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    public async Task<IActionResult> StartSession(CancellationToken ct)
    {
        var uid = User.GetFirebaseUid();
        _logger.LogInformation("POST /auth/session for {UserId}", uid);

        var (user, isNew) = await _userService.EnsureUserAsync(uid, User.GetEmail(), User.GetDisplayName(), ct);

        return Ok(new SessionResponse(
            user.Id,
            user.Email,
            user.DisplayName,
            user.Role,
            isNew,
            RoleSelected: user.Role is not null));
    }
}