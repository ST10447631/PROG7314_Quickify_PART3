using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Models;

/// <summary>
/// A Quickify account. The primary key is the Firebase UID, so the API can match
/// an incoming Firebase ID token straight to a row with no extra lookup table.
/// Also holds the user's settings (language, notifications, default address).
/// </summary>
public class User
{
    /// <summary>Firebase Authentication UID.</summary>
    [Key]
    [MaxLength(128)]
    public string Id { get; set; } = string.Empty;

    /// <summary>Null until the user completes the role-selection screen.</summary>
    public UserRole? Role { get; set; }

    [MaxLength(100)]
    public string DisplayName { get; set; } = string.Empty;

    [MaxLength(256)]
    public string Email { get; set; } = string.Empty;

    /// <summary>Only released to the other party once a job is confirmed (staged disclosure).</summary>
    [MaxLength(20)]
    public string? Phone { get; set; }

    // ---------- Settings ----------

    /// <summary>Preferred language code: "en", "zu" or "af".</summary>
    [MaxLength(5)]
    public string Language { get; set; } = "en";

    /// <summary>Optional notifications (promos, tips). Essential job alerts cannot be turned off.</summary>
    public bool MarketingNotificationsEnabled { get; set; } = true;

    /// <summary>Alerts when new quotes arrive (customer) or new nearby jobs appear (provider).</summary>
    public bool JobAlertsEnabled { get; set; } = true;

    public bool BiometricEnabled { get; set; } = false;

    public string? FcmToken { get; set; }

    // ---------- Authorisation ----------

    /// <summary>
    /// Can review provider verification documents. Never settable through the API:
    /// it is switched on directly in the database for one admin/test account.
    /// </summary>
    public bool IsAdmin { get; set; } = false;


    // ---------- Default address (customer) ----------

    [MaxLength(20)]
    public string? DefaultAddressLabel { get; set; }   // Home / Work / Other

    [MaxLength(250)]
    public string? DefaultAddress { get; set; }         // Exact address - never shown before confirmation

    [MaxLength(100)]
    public string? DefaultSuburb { get; set; }          // Shown to providers before confirmation

    public double? DefaultLatitude { get; set; }
    public double? DefaultLongitude { get; set; }

    public DateTime CreatedAt { get; set; } = DateTime.UtcNow;

    // ---------- Navigation ----------

    public ProviderProfile? ProviderProfile { get; set; }
    public ICollection<ServiceRequest> Requests { get; set; } = new List<ServiceRequest>();
    public ICollection<Quote> Quotes { get; set; } = new List<Quote>();
}