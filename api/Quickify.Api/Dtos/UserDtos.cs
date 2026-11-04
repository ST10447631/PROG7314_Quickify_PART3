using System.ComponentModel.DataAnnotations;
using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

// ---------- Requests (what the app sends) ----------

/// <summary>Body for PUT /api/v1/users/me/role. The role can only be set once.</summary>
public class SetRoleRequest
{
    [Required(ErrorMessage = "Role is required (Customer or Provider).")]
    public UserRole? Role { get; set; }
}

/// <summary>
/// Body for PUT /api/v1/users/me (Settings). Every field is optional -
/// the app only sends what the user changed; null means "leave as is".
/// </summary>
public class UpdateProfileRequest
{
    [StringLength(100, MinimumLength = 2, ErrorMessage = "Name must be 2-100 characters.")]
    public string? DisplayName { get; set; }

    /// <summary>South African mobile number: +27821234567 or 0821234567 (no spaces).</summary>
    [RegularExpression(@"^(\+27|0)[6-8]\d{8}$", ErrorMessage = "Enter a valid SA mobile number, e.g. 0821234567.")]
    public string? Phone { get; set; }

    /// <summary>"en" (English), "zu" (isiZulu) or "af" (Afrikaans).</summary>
    [RegularExpression("^(en|zu|af)$", ErrorMessage = "Language must be en, zu or af.")]
    public string? Language { get; set; }

    public bool? JobAlertsEnabled { get; set; }
    public bool? MarketingNotificationsEnabled { get; set; }
    public bool? BiometricEnabled { get; set; }

    public string? FcmToken { get; set; }
}

// ---------- Responses (what the API returns) ----------

/// <summary>The customer's saved default address.</summary>
public record AddressDto(
    string? Label,
    string? Address,
    string? Suburb,
    double? Latitude,
    double? Longitude);

/// <summary>Returned by GET/PUT /api/v1/users/me - everything the Settings screen needs.</summary>
public record UserProfileDto(
    string Id,
    string Email,
    string DisplayName,
    UserRole? Role,
    string? Phone,
    string Language,
    bool JobAlertsEnabled,
    bool MarketingNotificationsEnabled,
    bool BiometricEnabled,
    AddressDto? DefaultAddress,
    DateTime CreatedAt);

/// <summary>Consistent error body for 404 / 409 / 400 responses.</summary>
public record ErrorResponse(string Message);


/// <summary>
/// Body for PUT /api/v1/users/me/address. The API geocodes the address (Nominatim)
/// to get coordinates and the suburb shown to providers before a job is confirmed.
/// </summary>
public class SetAddressRequest
{
    [Required(ErrorMessage = "Address is required.")]
    [StringLength(250, MinimumLength = 5, ErrorMessage = "Address must be 5-250 characters.")]
    public string Address { get; set; } = string.Empty;

    /// <summary>"Home", "Work" or "Other".</summary>
    [RegularExpression("^(Home|Work|Other)$", ErrorMessage = "Label must be Home, Work or Other.")]
    public string Label { get; set; } = "Home";
}