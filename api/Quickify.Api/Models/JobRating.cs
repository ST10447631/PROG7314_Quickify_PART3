using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Models;

/// <summary>
/// One party's rating of the other after a completed job (UD5 - double-blind reviews).
/// The rating is stored immediately but stays hidden from the person it is about
/// until they have rated too, or the blind window closes. Neither side can see a
/// score before writing their own, so neither can retaliate against a low one.
/// Reference: Bolton, G., Greiner, B. and Ockenfels, A., 2013. Engineering trust:
/// reciprocity in the production of reputation information. Management Science, 59(2).
/// </summary>
public class JobRating
{
    [Key]
    public Guid Id { get; set; } = Guid.NewGuid();

    public Guid RequestId { get; set; }

    /// <summary>The user who wrote this rating.</summary>
    [MaxLength(128)]
    public string RaterId { get; set; } = string.Empty;

    /// <summary>The user this rating is about.</summary>
    [MaxLength(128)]
    public string RateeId { get; set; } = string.Empty;

    [Range(1, 5)]
    public int Stars { get; set; }

    [MaxLength(500)]
    public string? Review { get; set; }

    public DateTime CreatedAt { get; set; } = DateTime.UtcNow;

    // ---------- Navigation ----------

    public ServiceRequest Request { get; set; } = null!;
    public User Rater { get; set; } = null!;
    public User Ratee { get; set; } = null!;
}
