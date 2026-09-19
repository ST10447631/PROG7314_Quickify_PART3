using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Models;

/// <summary>
/// A document a provider uploads during onboarding to prove they are a legitimate business
/// (ID, proof of business address, trade certification, insurance).
/// PRIVATE: tied to the provider's account and never returned to customers -
/// customers only see the derived result (e.g. a "Verified" or "IOPSA" badge on a quote).
/// Regulated categories stay PendingVerification until the matching certification is Approved.
/// </summary>
public class VerificationDocument
{
    [Key]
    public Guid Id { get; set; } = Guid.NewGuid();

    [MaxLength(128)]
    public string ProviderId { get; set; } = string.Empty;

    public DocumentType Type { get; set; }

    /// <summary>Only set for trade certifications, e.g. "plumbing" for an IOPSA certificate.</summary>
    [MaxLength(50)]
    public string? CategoryId { get; set; }

    [MaxLength(200)]
    public string FileName { get; set; } = string.Empty;

    /// <summary>Blob storage path (POE). Never exposed publicly - access via short-lived links only.</summary>
    [MaxLength(500)]
    public string? FileUrl { get; set; }

    public DocumentStatus Status { get; set; } = DocumentStatus.Pending;

    [MaxLength(250)]
    public string? ReviewNotes { get; set; }

    public DateTime UploadedAt { get; set; } = DateTime.UtcNow;
    public DateTime? ReviewedAt { get; set; }

    /// <summary>Certifications expire - an expired document pauses the related category.</summary>
    public DateTime? ExpiresAt { get; set; }

    // ---------- Navigation ----------

    public ProviderProfile Provider { get; set; } = null!;
    public ServiceCategory? Category { get; set; }
}