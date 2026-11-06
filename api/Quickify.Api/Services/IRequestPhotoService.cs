using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

public interface IRequestPhotoService
{
    /// <summary>Stores one photo on the customer's own open request (max 3, JPG/PNG, 5 MB).</summary>
    Task<ServiceResult<RequestPhotoDto>> UploadAsync(string uid, Guid requestId, IFormFile file, CancellationToken ct = default);

    /// <summary>
    /// Short-lived read links for a request's photos. Callers must already have checked the
    /// viewer is allowed to see the request. Returns an empty list (never throws) if storage fails.
    /// </summary>
    Task<List<string>> GetReadUrlsAsync(Guid requestId, CancellationToken ct = default);
}