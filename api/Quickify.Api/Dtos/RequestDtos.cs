using System.ComponentModel.DataAnnotations;
using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

// ---------- Requests (what the app sends) ----------

/// <summary>One answer to a category's structured intake question (UD1).</summary>
public class IntakeAnswerRequest
{
    [Required, StringLength(50)]
    public string QuestionKey { get; set; } = string.Empty;

    [Required, StringLength(250)]
    public string AnswerValue { get; set; } = string.Empty;
}

/// <summary>
/// Body for POST /api/v1/requests. The customer's saved default address is used for location,
/// so the exact address never has to be sent again.
/// </summary>
public class CreateServiceRequestRequest
{
    [Required(ErrorMessage = "Category is required.")]
    public string CategoryId { get; set; } = string.Empty;

    [Required(ErrorMessage = "Description is required.")]
    [StringLength(500, MinimumLength = 20, ErrorMessage = "Description must be 20-500 characters.")]
    public string Description { get; set; } = string.Empty;

    /// <summary>"Emergency", "SameDay" or "Flexible".</summary>
    [Required(ErrorMessage = "Urgency is required.")]
    public Urgency? Urgency { get; set; }

    public List<IntakeAnswerRequest> IntakeAnswers { get; set; } = new();

    /// <summary>e.g. gate code - only released to the chosen provider after confirmation.</summary>
    [StringLength(250)]
    public string? AccessNotes { get; set; }
}

// ---------- Responses (what the API returns) ----------

/// <summary>Returned after creating a request - drives the "Request sent, notifying 7 plumbers" screen.</summary>
public record CreateServiceRequestResponse(
    Guid RequestId,
    RequestStatus Status,
    int ProvidersNotified,
    DateTime ExpiresAt);

/// <summary>One row in the customer's Requests tab.</summary>
public record ServiceRequestSummaryDto(
    Guid Id,
    string CategoryId,
    string CategoryName,
    string Description,
    Urgency Urgency,
    RequestStatus Status,
    string Suburb,
    int QuoteCount,
    DateTime CreatedAt,
    DateTime ExpiresAt);

/// <summary>An intake answer with its question text, for display.</summary>
public record IntakeAnswerDto(string QuestionKey, string Label, string AnswerValue);

/// <summary>
/// Full request detail. Staged disclosure: PreciseAddress, AccessNotes and CustomerPhone are null
/// for providers until the job is Confirmed (DetailsDisclosed = false).
/// </summary>
public record ServiceRequestDetailDto(
    Guid Id,
    string CategoryId,
    string CategoryName,
    string Description,
    Urgency Urgency,
    RequestStatus Status,
    string Suburb,
    double? DistanceKm,
    List<IntakeAnswerDto> IntakeAnswers,
    int QuoteCount,
    DateTime CreatedAt,
    DateTime ExpiresAt,
    DateTime? ConfirmedCalloutTime,
    string CustomerFirstName,
    bool DetailsDisclosed,
    string? PreciseAddress,
    string? AccessNotes,
    string? CustomerPhone,
    // Short-lived read links. Only filled for people allowed to see the request (owner, or a provider who can view it).
    List<string>? PhotoUrls = null);