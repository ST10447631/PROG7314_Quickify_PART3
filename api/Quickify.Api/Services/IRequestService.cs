using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>Service requests: creation with proximity matching, and read access with staged disclosure.</summary>
public interface IRequestService
{
    /// <summary>Creates a request from the customer's saved address and matches nearby providers.</summary>
    Task<ServiceResult<CreateServiceRequestResponse>> CreateAsync(string uid, CreateServiceRequestRequest request, CancellationToken ct = default);

    /// <summary>The signed-in customer's requests, newest first.</summary>
    Task<ServiceResult<List<ServiceRequestSummaryDto>>> GetMineAsync(string uid, CancellationToken ct = default);

    /// <summary>One request, with fields hidden or shown depending on who is asking and the job stage.</summary>
    Task<ServiceResult<ServiceRequestDetailDto>> GetByIdAsync(string uid, Guid requestId, CancellationToken ct = default);
}