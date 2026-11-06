using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Options;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;
using Quickify.Api.Services.Storage;

namespace Quickify.Api.Services;

/// <summary>
/// Customer photos on a service request. Same approach as DocumentService: the real file type is
/// read from the first bytes, the blob name is generated here, and the container is private.
/// </summary>
public class RequestPhotoService : IRequestPhotoService
{
    private const long MaxBytes = 5 * 1024 * 1024;
    private const int MaxPhotos = 3;

    private static readonly RequestStatus[] OpenStatuses = { RequestStatus.Requested, RequestStatus.Quoted };

    private readonly QuickifyDbContext _db;
    private readonly IBlobService _blobs;
    private readonly BlobStorageOptions _options;
    private readonly ILogger<RequestPhotoService> _logger;

    public RequestPhotoService(
        QuickifyDbContext db, IBlobService blobs, IOptions<BlobStorageOptions> options, ILogger<RequestPhotoService> logger)
    {
        _db = db;
        _blobs = blobs;
        _options = options.Value;
        _logger = logger;
    }

    public async Task<ServiceResult<RequestPhotoDto>> UploadAsync(
        string uid, Guid requestId, IFormFile file, CancellationToken ct = default)
    {
        // 404 for "not yours" as well as "doesn't exist", so request ids can't be probed
        var request = await _db.ServiceRequests.FirstOrDefaultAsync(r => r.Id == requestId && r.CustomerId == uid, ct);
        if (request is null)
        {
            return ServiceResult<RequestPhotoDto>.NotFound("Request not found.");
        }
        if (!OpenStatuses.Contains(request.Status))
        {
            return ServiceResult<RequestPhotoDto>.Conflict("Photos can only be added while the request is open.");
        }

        var existingCount = await _db.RequestPhotos.CountAsync(p => p.RequestId == requestId, ct);
        if (existingCount >= MaxPhotos)
        {
            return ServiceResult<RequestPhotoDto>.Conflict($"A request can have at most {MaxPhotos} photos.");
        }

        if (file.Length == 0)
        {
            return ServiceResult<RequestPhotoDto>.Validation("That file is empty.");
        }
        if (file.Length > MaxBytes)
        {
            return ServiceResult<RequestPhotoDto>.Validation("That photo is too large. The limit is 5 MB.");
        }

        var (contentType, extension) = await DetectImageAsync(file, ct);
        if (contentType is null)
        {
            return ServiceResult<RequestPhotoDto>.Validation("Only JPG or PNG photos are accepted.");
        }

        var blobName = $"{requestId:N}/{Guid.NewGuid():N}{extension}";
        await using (var stream = file.OpenReadStream())
        {
            await _blobs.UploadAsync(_options.PhotosContainer, blobName, stream, contentType, ct);
        }

        var photo = new RequestPhoto { RequestId = requestId, BlobName = blobName };
        _db.RequestPhotos.Add(photo);

        try
        {
            await _db.SaveChangesAsync(ct);
        }
        catch
        {
            // No orphan file if the row could not be saved
            await _blobs.DeleteAsync(_options.PhotosContainer, blobName, CancellationToken.None);
            throw;
        }

        _logger.LogInformation("Customer {UserId} added photo {PhotoId} ({Bytes} bytes) to request {RequestId}",
            uid, photo.Id, file.Length, requestId);

        return ServiceResult<RequestPhotoDto>.Ok(new RequestPhotoDto(photo.Id, existingCount + 1));
    }

    public async Task<List<string>> GetReadUrlsAsync(Guid requestId, CancellationToken ct = default)
    {
        try
        {
            var names = await _db.RequestPhotos
                .AsNoTracking()
                .Where(p => p.RequestId == requestId)
                .OrderBy(p => p.UploadedAt)
                .Select(p => p.BlobName)
                .ToListAsync(ct);

            // 30 minutes: long enough to quote on a job, short enough that a copied link dies quickly
            return names
                .Select(n => _blobs.GetReadUrl(_options.PhotosContainer, n, TimeSpan.FromMinutes(30)).ToString())
                .ToList();
        }
        catch (Exception ex)
        {
            // A storage problem must not break the request detail screen
            _logger.LogWarning(ex, "Could not build photo links for request {RequestId}", requestId);
            return new List<string>();
        }
    }

    /// <summary>JPEG / PNG from the first bytes (magic numbers). Duplicated from DocumentService on purpose: no refactor of working code this late.</summary>
    private static async Task<(string? ContentType, string Extension)> DetectImageAsync(IFormFile file, CancellationToken ct)
    {
        var header = new byte[8];
        await using var stream = file.OpenReadStream();
        var read = await stream.ReadAtLeastAsync(header, header.Length, throwOnEndOfStream: false, ct);

        if (read >= 8 && header[0] == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47)
            return ("image/png", ".png");

        if (read >= 3 && header[0] == 0xFF && header[1] == 0xD8 && header[2] == 0xFF)
            return ("image/jpeg", ".jpg");

        return (null, string.Empty);
    }
}