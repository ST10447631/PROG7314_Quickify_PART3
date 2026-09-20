using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>Provider onboarding and availability.</summary>
public interface IProviderService
{
    /// <summary>The signed-in provider's business profile.</summary>
    Task<ServiceResult<ProviderProfileDto>> GetProfileAsync(string uid, CancellationToken ct = default);

    /// <summary>Saves business details, geocodes the base address and replaces the offered categories.</summary>
    Task<ServiceResult<ProviderProfileDto>> UpdateProfileAsync(string uid, UpdateProviderProfileRequest request, CancellationToken ct = default);

    /// <summary>Turns the "Accepting jobs" toggle on or off.</summary>
    Task<ServiceResult<ProviderProfileDto>> SetAvailabilityAsync(string uid, bool isAvailable, CancellationToken ct = default);
}