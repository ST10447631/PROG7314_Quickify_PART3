using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Dtos;

// ---------- Request ----------

/// <summary>Body for POST /api/v1/requests/{id}/rating.</summary>
public class SubmitRatingRequest
{
    [Required(ErrorMessage = "A star rating is required.")]
    [Range(1, 5, ErrorMessage = "Stars must be between 1 and 5.")]
    public int? Stars { get; set; }

    [StringLength(500, ErrorMessage = "A review can be at most 500 characters.")]
    public string? Review { get; set; }
}

// ---------- Response ----------

/// <summary>
/// The caller's own rating for a job plus, once the blind is lifted, the one
/// written about them. Counterparty fields stay null until both sides have
/// rated or the blind window has passed.
/// </summary>
public record RatingResponse(
    Guid RequestId,

    /// <summary>True once the caller has submitted their own rating.</summary>
    bool HasRated,
    int? Stars,
    string? Review,
    DateTime? RatedAt,

    /// <summary>Who the caller is rating, for the screen heading.</summary>
    string? CounterpartyName,

    /// <summary>True once the other side's rating has been released to the caller.</summary>
    bool CounterpartyVisible,
    int? CounterpartyStars,
    string? CounterpartyReview);
