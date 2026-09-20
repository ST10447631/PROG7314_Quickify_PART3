using System.ComponentModel.DataAnnotations;
using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

// ---------- Requests ----------

/// <summary>
/// Body for POST /api/v1/requests/{id}/quotes. The typed Amount is authoritative -
/// it's what the customer compares and accepts (an optional PDF is supporting info only, POE phase).
/// </summary>
public class SubmitQuoteRequest
{
    [Required(ErrorMessage = "Price is required.")]
    [Range(typeof(decimal), "50", "100000", ErrorMessage = "Price must be between R50 and R100 000.")]
    public decimal? Amount { get; set; }

    /// <summary>"Within1Hour", "Within3Hours", "Today" or "Tomorrow".</summary>
    [Required(ErrorMessage = "Arrival window is required.")]
    public ArrivalWindow? ArrivalWindow { get; set; }

    [StringLength(500, ErrorMessage = "Note can be at most 500 characters.")]
    public string? Note { get; set; }
}

/// <summary>Body for POST /api/v1/requests/{id}/accept.</summary>
public class AcceptQuoteRequest
{
    [Required(ErrorMessage = "QuoteId is required.")]
    public Guid? QuoteId { get; set; }
}

// ---------- Responses ----------

/// <summary>
/// A quote as shown on the comparison and detail screens. Contains provider trust signals
/// (tier, rating, badges, distance) but no customer data - staged disclosure is preserved.
/// </summary>
public record QuoteDto(
    Guid Id,
    Guid RequestId,
    string ProviderId,
    string BusinessName,
    ReliabilityTier Tier,
    decimal RatingMean,
    int CompletedJobCount,
    double? DistanceKm,
    List<string> Badges,
    decimal Amount,
    ArrivalWindow ArrivalWindow,
    string? Note,
    QuoteStatus Status,
    DateTime SubmittedAt);

/// <summary>Returned after a customer accepts a quote.</summary>
public record AcceptQuoteResponse(Guid RequestId, RequestStatus Status, QuoteDto AcceptedQuote);