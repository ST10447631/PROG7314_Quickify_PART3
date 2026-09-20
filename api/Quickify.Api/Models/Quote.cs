using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace Quickify.Api.Models;

/// <summary>
/// A provider's quote on a request (UD2 - Structured Quoting).
/// Rules enforced by the API: max 5 quotes per request, one quote per provider per request,
/// the typed Amount is authoritative (any attached PDF is supporting info only),
/// and accepting one quote rejects the rest.
/// </summary>
public class Quote
{
    [Key]
    public Guid Id { get; set; } = Guid.NewGuid();

    public Guid RequestId { get; set; }

    [MaxLength(128)]
    public string ProviderId { get; set; } = string.Empty;

    /// <summary>Authoritative price in Rand - what the customer compares and accepts.</summary>
    [Column(TypeName = "decimal(10,2)")]
    public decimal Amount { get; set; }

    public ArrivalWindow ArrivalWindow { get; set; } = ArrivalWindow.Today;

    [MaxLength(500)]
    public string? Note { get; set; }

    /// <summary>Optional itemised PDF (Blob storage - POE phase).</summary>
    [MaxLength(500)]
    public string? DocumentUrl { get; set; }

    public QuoteStatus Status { get; set; } = QuoteStatus.Pending;

    public DateTime SubmittedAt { get; set; } = DateTime.UtcNow;

    // ---------- Navigation ----------

    public ServiceRequest Request { get; set; } = null!;
    public User Provider { get; set; } = null!;
}