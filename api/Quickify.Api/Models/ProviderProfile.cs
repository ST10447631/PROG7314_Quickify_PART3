using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace Quickify.Api.Models;

/// <summary>
/// Extra business details for users with the Provider role (one-to-one with User).
/// Base location + radius drive proximity matching (haversine).
/// </summary>
public class ProviderProfile
{
    /// <summary>Same value as User.Id (shared primary key).</summary>
    [Key]
    [MaxLength(128)]
    public string UserId { get; set; } = string.Empty;

    [MaxLength(120)]
    public string BusinessName { get; set; } = string.Empty;

    [MaxLength(256)]
    public string? BusinessEmail { get; set; }

    [MaxLength(100)]
    public string? BaseSuburb { get; set; }

    public double BaseLatitude { get; set; }
    public double BaseLongitude { get; set; }

    /// <summary>Requests further away than this are not broadcast to the provider.</summary>
    [Range(1, 100)]
    public int ServiceRadiusKm { get; set; } = 25;

    /// <summary>"Accepting jobs" toggle on the provider home screen.</summary>
    public bool IsAvailable { get; set; } = true;

    /// <summary>True once identity + proof of business address are approved.</summary>
    public bool IsVerified { get; set; } = false;

    // ---------- Reliability (recalculated on job completion) ----------

    public ReliabilityTier Tier { get; set; } = ReliabilityTier.Bronze;

    [Column(TypeName = "decimal(3,2)")]
    public decimal RatingMean { get; set; } = 0;

    public int CompletedJobCount { get; set; } = 0;

    // ---------- Navigation ----------

    public User User { get; set; } = null!;
    public ICollection<ProviderCategory> Categories { get; set; } = new List<ProviderCategory>();

    /// <summary>Private onboarding documents - never returned to customers.</summary>
    public ICollection<VerificationDocument> Documents { get; set; } = new List<VerificationDocument>();
}
