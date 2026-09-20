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