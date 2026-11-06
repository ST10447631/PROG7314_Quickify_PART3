using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Models;

/// <summary>
/// A customer's request for help. Broadcast to nearby matching providers,
/// who respond with quotes (max 5). Moves through the RequestStatus lifecycle.
/// </summary>
public class ServiceRequest
{
    [Key]
    public Guid Id { get; set; } = Guid.NewGuid();

    [MaxLength(128)]
    public string CustomerId { get; set; } = string.Empty;

    [MaxLength(50)]
    public string CategoryId { get; set; } = string.Empty;

    /// <summary>Free-text problem description (20-500 characters).</summary>
    [MaxLength(500)]
    public string Description { get; set; } = string.Empty;

    public Urgency Urgency { get; set; } = Urgency.SameDay;

    public RequestStatus Status { get; set; } = RequestStatus.Requested;

    // ---------- Location (staged disclosure) ----------

    /// <summary>Visible to providers from the start.</summary>
    [MaxLength(100)]
    public string Suburb { get; set; } = string.Empty;

    /// <summary>Used for distance matching only - never sent to providers before confirmation.</summary>
    public double Latitude { get; set; }
    public double Longitude { get; set; }

    /// <summary>Released to the accepted provider only once the job is Confirmed.</summary>
    [MaxLength(250)]
    public string PreciseAddress { get; set; } = string.Empty;

    [MaxLength(250)]
    public string? AccessNotes { get; set; }

    // ---------- Lifecycle ----------

    public DateTime CreatedAt { get; set; } = DateTime.UtcNow;

    /// <summary>Open requests expire 24 hours after creation.</summary>
    public DateTime ExpiresAt { get; set; } = DateTime.UtcNow.AddHours(24);

    /// <summary>Set when the customer accepts a quote.</summary>
    public Guid? AcceptedQuoteId { get; set; }

    /// <summary>Agreed callout time, set when the job is Confirmed.</summary>
    public DateTime? ConfirmedCalloutTime { get; set; }

    public DateTime? CompletedAt { get; set; }

    /// <summary>
    /// Who cancelled, when the request was cancelled. Recorded because a provider
    /// abandoning a job they won counts against their reliability tier, while a
    /// customer changing their mind says nothing about the provider.
    /// </summary>
    [MaxLength(128)]
    public string? CancelledBy { get; set; }

    // ---------- Navigation ----------

    public User Customer { get; set; } = null!;
    public ServiceCategory Category { get; set; } = null!;
    public ICollection<IntakeResponse> IntakeResponses { get; set; } = new List<IntakeResponse>();
    public ICollection<Quote> Quotes { get; set; } = new List<Quote>();

    // Customer photos (max 3, enforced by RequestPhotoService)
    public ICollection<RequestPhoto> Photos { get; set; } = new List<RequestPhoto>();
}
