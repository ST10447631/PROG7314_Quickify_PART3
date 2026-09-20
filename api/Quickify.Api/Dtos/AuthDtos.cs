using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

/// <summary>
/// Returned by POST /api/v1/auth/session after the app signs in with Firebase.
/// The app uses RoleSelected to decide whether to show the role-selection screen or go to Home.
/// </summary>
public record SessionResponse(
    string UserId,
    string Email,
    string DisplayName,
    UserRole? Role,
    bool IsNewUser,
    bool RoleSelected);