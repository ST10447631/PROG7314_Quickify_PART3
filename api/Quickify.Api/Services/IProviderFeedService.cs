using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>The provider's job views: open nearby requests, and jobs they have won.</summary>
public interface IProviderFeedService
{
    /// <summary>
    /// Open, unexpired requests in the provider's active categories and within their travel radius,
    /// emergencies first, then newest.
    /// </summary>
    Task<ServiceResult<List<FeedItemDto>>> GetFeedAsync(string uid, CancellationToken ct = default);

    /// <summary>
    /// Jobs where the provider's quote was accepted, active ones first.
    /// Address and customer phone appear only once the job is Confirmed.
    /// </summary>
    Task<ServiceResult<List<ProviderJobDto>>> GetMyJobsAsync(string uid, CancellationToken ct = default);
}
