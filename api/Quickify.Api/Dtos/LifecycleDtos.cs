using System.ComponentModel.DataAnnotations;
using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

// ---------- Requests ----------

/// <summary>
/// Body for POST /api/v1/requests/{id}/confirm-time.
/// Confirming is the disclosure gate: the exact address and both phone numbers
/// are released to the accepted provider only at this point.
/// </summary>
public class ConfirmTimeRequest
{
    [Required(ErrorMessage = "Callout time is required.")]
    public DateTime? CalloutTime { get; set; }
}

/// <summary>Body for POST /api/v1/requests/{id}/cancel.</summary>
public class CancelRequestRequest
{
    /// <summary>Reason code, e.g. "No longer required", "Resolved it myself", "Unable to attend".</summary>
    [Required(ErrorMessage = "A reason is required.")]
    [StringLength(60, MinimumLength = 3, ErrorMessage = "Reason must be 3-60 characters.")]
    public string Reason { get; set; } = string.Empty;

    [StringLength(250, ErrorMessage = "Note can be at most 250 characters.")]
    public string? Note { get; set; }
}

// ---------- Response ----------

/// <summary>
/// The result of a lifecycle transition - drives the job status tracker (UD3).
/// Address and phone fields are only populated once the job is Confirmed.
/// </summary>
public record LifecycleResponse(
    Guid RequestId,
    RequestStatus Status,
    DateTime? ConfirmedCalloutTime,
    DateTime? CompletedAt,
    bool DetailsDisclosed,
    string? PreciseAddress,
    string? AccessNotes,
    string? CustomerPhone,
    string? ProviderPhone,
    string? ProviderBusinessName,
    decimal? AgreedAmount);
