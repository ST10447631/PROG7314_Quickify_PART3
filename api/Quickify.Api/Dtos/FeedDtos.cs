using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

/// <summary>
/// One card in the provider's "Nearby requests" feed.
/// Staged disclosure: suburb + approximate location only (rounded to ~1 km) - never the exact address.
/// </summary>
public record FeedItemDto(
    Guid RequestId,
    string CategoryId,
    string CategoryName,
    Urgency Urgency,
    RequestStatus Status,
    string Suburb,
    double DistanceKm,
    double ApproxLatitude,
    double ApproxLongitude,
    string DescriptionPreview,
    int ActiveQuoteCount,
    int MaxQuotes,
    bool QuoteSlotsFull,
    QuoteStatus? MyQuoteStatus,
    DateTime CreatedAt,
    DateTime ExpiresAt);

/// <summary>
/// A job the provider has won (their quote was accepted) - drives the provider's
/// "My jobs" screen with the en-route / complete actions.
/// Staged disclosure: PreciseAddress, AccessNotes and CustomerPhone are null
/// until the customer confirms the callout time (DetailsDisclosed = true).
/// </summary>
public record ProviderJobDto(
    Guid RequestId,
    Guid QuoteId,
    string CategoryId,
    string CategoryName,
    Urgency Urgency,
    RequestStatus Status,
    string Suburb,
    string Description,
    decimal Amount,
    ArrivalWindow ArrivalWindow,
    DateTime? ConfirmedCalloutTime,
    DateTime? CompletedAt,
    string CustomerFirstName,
    bool DetailsDisclosed,
    string? PreciseAddress,
    string? AccessNotes,
    string? CustomerPhone);
