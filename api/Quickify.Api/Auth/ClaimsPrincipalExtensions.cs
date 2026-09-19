using System.Security.Claims;

namespace Quickify.Api.Auth;

/// <summary>
/// Helpers to read the caller's identity from a validated Firebase ID token.
/// Firebase puts the user's UID in "sub", plus "email" and "name" claims.
/// Reference: Google, 2025. Verify ID tokens using a third-party JWT library.
/// Available at: https://firebase.google.com/docs/auth/admin/verify-id-tokens
/// </summary>
public static class ClaimsPrincipalExtensions
{
    /// <summary>The Firebase UID - also the primary key of the Users table.</summary>
    public static string GetFirebaseUid(this ClaimsPrincipal user) =>
        user.FindFirstValue("sub")
        ?? user.FindFirstValue("user_id")
        ?? throw new InvalidOperationException("Authenticated token does not contain a user id.");

    public static string GetEmail(this ClaimsPrincipal user) =>
        user.FindFirstValue("email") ?? string.Empty;

    public static string GetDisplayName(this ClaimsPrincipal user) =>
        user.FindFirstValue("name") ?? string.Empty;
}
