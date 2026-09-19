using System.ComponentModel.DataAnnotations;
using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

// ---------- Requests ----------

/// <summary>
/// Body for PUT /api/v1/provider/profile - provider onboarding (business, work area, categories).
/// The base address is geocoded by the API; only the suburb + coordinates are stored.
/// </summary>
public class UpdateProviderProfileRequest
{
    [Required(ErrorMessage = "Business name is required.")]
    [StringLength(120, MinimumLength = 2, ErrorMessage = "Business name must be 2-120 characters.")]
    public string BusinessName { get; set; } = string.Empty;

    [EmailAddress(ErrorMessage = "Enter a valid business email.")]
    public string? BusinessEmail { get; set; }

    [Required(ErrorMessage = "Base address is required.")]
    [StringLength(250, MinimumLength = 5, ErrorMessage = "Base address must be 5-250 characters.")]
    public string BaseAddress { get; set; } = string.Empty;

    /// <summary>Requests further than this from the base are not shown to the provider.</summary>
    [Range(1, 100, ErrorMessage = "Travel radius must be between 1 and 100 km.")]
    public int ServiceRadiusKm { get; set; } = 25;

    /// <summary>Category ids the provider offers, e.g. ["plumbing", "handyman"].</summary>
    [Required]
    [MinLength(1, ErrorMessage = "Select at least one category.")]
    public List<string> CategoryIds { get; set; } = new();
}

/// <summary>Body for PUT /api/v1/provider/availability - the "Accepting jobs" toggle.</summary>
public class SetAvailabilityRequest
{
    [Required(ErrorMessage = "IsAvailable is required.")]
    public bool? IsAvailable { get; set; }
}

// ---------- Responses ----------

/// <summary>A category the provider offers and whether it's active for matching.</summary>
public record ProviderCategoryDto(string CategoryId, string Name, ProviderCategoryStatus Status);

/// <summary>Returned by the provider profile endpoints.</summary>
public record ProviderProfileDto(
    string UserId,
    string BusinessName,
    string? BusinessEmail,
    string? BaseSuburb,
    double BaseLatitude,
    double BaseLongitude,
    int ServiceRadiusKm,
    bool IsAvailable,
    bool IsVerified,
    ReliabilityTier Tier,
    decimal RatingMean,
    int CompletedJobCount,
    List<ProviderCategoryDto> Categories);
