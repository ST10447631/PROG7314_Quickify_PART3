using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>User account operations (grows with settings endpoints in the next step).</summary>
public interface IUserService
{
    /// <summary>
    /// Returns the user for this Firebase UID, creating the row on first sign-in.
    /// IsNew is true when the account was just created.
    /// </summary>
    Task<(User User, bool IsNew)> EnsureUserAsync(string uid, string email, string displayName, CancellationToken ct = default);
}