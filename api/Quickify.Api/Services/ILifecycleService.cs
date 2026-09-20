using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>
/// Job lifecycle state machine (UD3):
/// Requested -> Quoted -> Accepted -> Confirmed -> EnRoute -> Completed,
/// with Cancelled as a side exit. Transitions are strict - no step can be skipped.
/// </summary>
public interface ILifecycleService
{
    /// <summary>Customer confirms the callout time (Accepted -> Confirmed). Releases address and contact details.</summary>
    Task<ServiceResult<LifecycleResponse>> ConfirmTimeAsync(string uid, Guid requestId, ConfirmTimeRequest request, CancellationToken ct = default);

    /// <summary>Accepted provider marks they are on the way (Confirmed -> EnRoute).</summary>
    Task<ServiceResult<LifecycleResponse>> SetEnRouteAsync(string uid, Guid requestId, CancellationToken ct = default);

    /// <summary>Accepted provider marks the job done (Confirmed/EnRoute -> Completed).</summary>
    Task<ServiceResult<LifecycleResponse>> CompleteAsync(string uid, Guid requestId, CancellationToken ct = default);

    /// <summary>Customer or accepted provider cancels before completion.</summary>
    Task<ServiceResult<LifecycleResponse>> CancelAsync(string uid, Guid requestId, CancelRequestRequest request, CancellationToken ct = default);
}
