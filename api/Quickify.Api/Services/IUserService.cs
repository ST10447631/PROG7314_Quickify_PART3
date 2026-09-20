using Quickify.Api.Dtos;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>User account operations: session provisioning, role selection, settings and address.</summary>
public interface IUserService
{
    /// <summary>
    /// Returns the user for this Firebase UID, creating the row on first sign-in.
    /// IsNew is true when the account was just created.
    /// </summary>
    Task<(User User, bool IsNew)> EnsureUserAsync(string uid, string email, string displayName, CancellationToken ct = default);

    /// <summary>Profile + settings for the signed-in user.</summary>
    Task<ServiceResult<UserProfileDto>> GetProfileAsync(string uid, CancellationToken ct = default);

    /// <summary>Sets the Customer/Provider role once. Providers also get an empty provider profile.</summary>
    Task<ServiceResult<UserProfileDto>> SetRoleAsync(string uid, UserRole role, CancellationToken ct = default);

    /// <summary>Applies Settings changes (only fields that are not null).</summary>
    Task<ServiceResult<UserProfileDto>> UpdateProfileAsync(string uid, UpdateProfileRequest request, CancellationToken ct = default);

    /// <summary>Geocodes and saves the customer's default address.</summary>
    Task<ServiceResult<UserProfileDto>> SetAddressAsync(string uid, SetAddressRequest request, CancellationToken ct = default);
}
