using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>The provider's job feed: open requests they're eligible to quote on.</summary>
public interface IProviderFeedService
{
    /// <summary>
    /// Open, unexpired requests in the provider's active categories and within their travel radius,
    /// emergencies first, then newest.
    /// </summary>
    Task<ServiceResult<List<FeedItemDto>>> GetFeedAsync(string uid, CancellationToken ct = default);
}