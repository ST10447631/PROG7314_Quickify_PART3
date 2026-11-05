using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Options;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;
using Quickify.Api.Services.Storage;

namespace Quickify.Api.Services;

/// <summary>
/// Provider verification documents (UD5): validates the upload, stores the file in the PRIVATE
/// blob container and records a Pending VerificationDocument row.
/// Reviewing (approve/reject) belongs to VerificationService, not here.
/// </summary>
public class DocumentService : IDocumentService
{
    private const long MaxBytes = 5 * 1024 * 1024;

    private readonly QuickifyDbContext _db;
    private readonly IBlobService _blobs;
    private readonly BlobStorageOptions _options;
    private readonly ILogger<DocumentService> _logger;

    public DocumentService(
        QuickifyDbContext db, IBlobService blobs, IOptions<BlobStorageOptions> options, ILogger<DocumentService> logger)
    {
        _db = db;
        _blobs = blobs;
        _options = options.Value;
        _logger = logger;
    }

    public async Task<ServiceResult<VerificationDocumentDto>> UploadAsync(
        string uid, IFormFile file, DocumentType type, string? categoryId, CancellationToken ct = default)
    {
        var user = await _db.Users
            .Include(u => u.ProviderProfile!)
                .ThenInclude(p => p.Categories)
            .FirstOrDefaultAsync(u => u.Id == uid, ct);

        if (user is null)
        {
            return ServiceResult<VerificationDocumentDto>.NotFound("User not found. Call POST /api/v1/auth/session first.");
        }
        if (user.Role != UserRole.Provider)
        {
            return ServiceResult<VerificationDocumentDto>.Forbidden("Only provider accounts can upload verification documents.");
        }
        var profile = user.ProviderProfile;
        if (profile is null)
        {
            return ServiceResult<VerificationDocumentDto>.Validation("Complete your business profile before uploading documents.");
        }

        // 1. File checks. The real file type is read from the first bytes, not the client's claim.
        if (file.Length == 0)
        {
            return ServiceResult<VerificationDocumentDto>.Validation("That file is empty.");
        }
        if (file.Length > MaxBytes)
        {
            return ServiceResult<VerificationDocumentDto>.Validation("That file is too large. The limit is 5 MB.");
        }
        var kind = await DetectKindAsync(file, ct);
        if (kind is null)
        {
            return ServiceResult<VerificationDocumentDto>.Validation("Only PDF, JPG or PNG files are accepted.");
        }

        // 2. Trade certificates belong to one of the provider's categories
        string? category = null;
        if (type == DocumentType.TradeCertification)
        {
            category = categoryId?.Trim().ToLowerInvariant();
            if (string.IsNullOrEmpty(category))
            {
                return ServiceResult<VerificationDocumentDto>.Validation("Choose which category this certificate is for.");
            }
            if (!profile.Categories.Any(c => c.CategoryId == category))
            {
                return ServiceResult<VerificationDocumentDto>.Validation("You don't offer that category. Add it to your profile first.");
            }
        }

        // 3. One live document per type (+ category): wait for review, or re-upload only after a rejection
        var existing = await _db.VerificationDocuments.FirstOrDefaultAsync(d =>
            d.ProviderId == uid && d.Type == type && d.CategoryId == category &&
            (d.Status == DocumentStatus.Pending || d.Status == DocumentStatus.Approved), ct);

        if (existing is not null)
        {
            return ServiceResult<VerificationDocumentDto>.Conflict(existing.Status == DocumentStatus.Pending
                ? "You already have this document waiting for review."
                : "This document is already approved.");
        }

        // 4. Store the file. The blob name is generated here - the user's file name is never used as a path.
        var blobName = $"{uid}/{Guid.NewGuid():N}{kind.Extension}";
        await using (var stream = file.OpenReadStream())
        {
            await _blobs.UploadAsync(_options.Container, blobName, stream, kind.ContentType, ct);
        }

        var doc = new VerificationDocument
        {
            ProviderId = uid,
            Type = type,
            CategoryId = category,
            FileName = SafeFileName(file.FileName),
            FileUrl = blobName,
            Status = DocumentStatus.Pending
        };
        _db.VerificationDocuments.Add(doc);

        try
        {
            await _db.SaveChangesAsync(ct);
        }
        catch
        {
            // Don't leave an orphan file in the container if the row could not be saved
            await _blobs.DeleteAsync(_options.Container, blobName, CancellationToken.None);
            throw;
        }

        _logger.LogInformation(
            "Provider {UserId} uploaded {Type} ({Bytes} bytes) as document {DocumentId}",
            uid, type, file.Length, doc.Id);

        return ServiceResult<VerificationDocumentDto>.Ok(ToDto(doc));
    }

    public async Task<ServiceResult<List<VerificationDocumentDto>>> ListMineAsync(string uid, CancellationToken ct = default)
    {
        var docs = await _db.VerificationDocuments
            .AsNoTracking()
            .Where(d => d.ProviderId == uid)
            .OrderByDescending(d => d.UploadedAt)
            .ToListAsync(ct);

        return ServiceResult<List<VerificationDocumentDto>>.Ok(docs.Select(ToDto).ToList());
    }

    // ---------- Helpers ----------

    // Shared with VerificationService so both return the same shape
    internal static VerificationDocumentDto ToDto(VerificationDocument d) => new(
        d.Id, d.Type, d.CategoryId, d.FileName, d.Status, d.ReviewNotes, d.UploadedAt, d.ReviewedAt, d.ExpiresAt);

    private sealed record FileKind(string ContentType, string Extension);

    /// <summary>Identifies PDF / PNG / JPEG from the file's first bytes (magic numbers).</summary>
    private static async Task<FileKind?> DetectKindAsync(IFormFile file, CancellationToken ct)
    {
        var header = new byte[8];
        await using var stream = file.OpenReadStream();
        var read = await stream.ReadAtLeastAsync(header, header.Length, throwOnEndOfStream: false, ct);

        if (read >= 5 && header[0] == 0x25 && header[1] == 0x50 && header[2] == 0x44 && header[3] == 0x46 && header[4] == 0x2D)
            return new FileKind("application/pdf", ".pdf");

        if (read >= 8 && header[0] == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47)
            return new FileKind("image/png", ".png");

        if (read >= 3 && header[0] == 0xFF && header[1] == 0xD8 && header[2] == 0xFF)
            return new FileKind("image/jpeg", ".jpg");

        return null;
    }

    private static string SafeFileName(string name)
    {
        var clean = Path.GetFileName(name).Trim();
        if (clean.Length == 0) clean = "document";
        return clean.Length <= 200 ? clean : clean[..200];
    }
}