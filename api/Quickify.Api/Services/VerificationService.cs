using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Options;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;
using Quickify.Api.Services.Storage;

namespace Quickify.Api.Services;

/// <summary>
/// Owns every verification decision (UD5). This is the ONLY place that writes
/// ProviderProfile.IsVerified, and the only place that activates a category after
/// its trade certificate is approved - two writers on one field is how data drifts.
///
/// IsVerified = an Approved, unexpired IdentityDocument AND ProofOfBusinessAddress.
/// </summary>
public class VerificationService : IVerificationService
{
    private const string AdminOnly = "Admin access required.";

    private readonly QuickifyDbContext _db;
    private readonly IBlobService _blobs;
    private readonly IPushNotificationService _push;
    private readonly BlobStorageOptions _options;
    private readonly ILogger<VerificationService> _logger;

    public VerificationService(
        QuickifyDbContext db, IBlobService blobs, IPushNotificationService push,
        IOptions<BlobStorageOptions> options, ILogger<VerificationService> logger)
    {
        _db = db;
        _blobs = blobs;
        _push = push;
        _options = options.Value;
        _logger = logger;
    }

    public async Task<ServiceResult<List<PendingDocumentDto>>> ListPendingAsync(string adminUid, CancellationToken ct = default)
    {
        if (!await IsAdminAsync(adminUid, ct))
        {
            _logger.LogWarning("Non-admin {UserId} tried to list pending documents", adminUid);
            return ServiceResult<List<PendingDocumentDto>>.Forbidden(AdminOnly);
        }

        var pending = await _db.VerificationDocuments
            .AsNoTracking()
            .Include(d => d.Provider)
            .Where(d => d.Status == DocumentStatus.Pending && d.FileUrl != null)
            .OrderBy(d => d.UploadedAt)
            .ToListAsync(ct);

        var result = pending.Select(d => new PendingDocumentDto(
            d.Id,
            d.ProviderId,
            d.Provider.BusinessName,
            d.Type,
            d.CategoryId,
            d.FileName,
            d.UploadedAt,
            _blobs.GetReadUrl(_options.Container, d.FileUrl!).ToString())).ToList();

        return ServiceResult<List<PendingDocumentDto>>.Ok(result);
    }

    public Task<ServiceResult<VerificationDocumentDto>> ApproveAsync(string adminUid, Guid documentId, CancellationToken ct = default)
        => ReviewAsync(adminUid, documentId, approve: true, reason: null, ct);

    public Task<ServiceResult<VerificationDocumentDto>> RejectAsync(string adminUid, Guid documentId, string reason, CancellationToken ct = default)
        => ReviewAsync(adminUid, documentId, approve: false, reason, ct);

    // ---------- Helpers ----------

    private async Task<ServiceResult<VerificationDocumentDto>> ReviewAsync(
        string adminUid, Guid documentId, bool approve, string? reason, CancellationToken ct)
    {
        if (!await IsAdminAsync(adminUid, ct))
        {
            _logger.LogWarning("Non-admin {UserId} tried to review document {DocumentId}", adminUid, documentId);
            return ServiceResult<VerificationDocumentDto>.Forbidden(AdminOnly);
        }

        var doc = await _db.VerificationDocuments
            .Include(d => d.Provider).ThenInclude(p => p.User)
            .Include(d => d.Provider).ThenInclude(p => p.Categories)
            .FirstOrDefaultAsync(d => d.Id == documentId, ct);

        if (doc is null)
        {
            return ServiceResult<VerificationDocumentDto>.NotFound("Document not found.");
        }
        if (doc.Status != DocumentStatus.Pending)
        {
            return ServiceResult<VerificationDocumentDto>.Conflict($"This document has already been reviewed ({doc.Status}).");
        }

        doc.Status = approve ? DocumentStatus.Approved : DocumentStatus.Rejected;
        doc.ReviewedAt = DateTime.UtcNow;
        doc.ReviewNotes = approve ? null : reason!.Trim();

        // An approved trade certificate switches that category on for matching
        if (approve && doc.Type == DocumentType.TradeCertification && doc.CategoryId is not null)
        {
            var category = doc.Provider.Categories.FirstOrDefault(c => c.CategoryId == doc.CategoryId);
            if (category is not null) category.Status = ProviderCategoryStatus.Active;
        }

        // Save the decision first so the IsVerified recalculation below can see it
        await _db.SaveChangesAsync(ct);
        await RecalculateIsVerifiedAsync(doc.Provider, ct);
        await _db.SaveChangesAsync(ct);

        _logger.LogInformation(
            "Document {DocumentId} ({Type}) {Decision} by {AdminId}; provider {ProviderId} IsVerified={IsVerified}",
            doc.Id, doc.Type, doc.Status, adminUid, doc.ProviderId, doc.Provider.IsVerified);

        // Best effort - SendPushAsync swallows its own errors. Empty requestId: documents aren't tied to a request.
        var title = approve ? "Document approved" : "Document rejected";
        var body = approve
            ? $"Your {Describe(doc.Type)} was approved."
            : $"Your {Describe(doc.Type)} was rejected: {doc.ReviewNotes}";
        await _push.SendPushAsync(doc.Provider.User.FcmToken, title, body, string.Empty);

        return ServiceResult<VerificationDocumentDto>.Ok(DocumentService.ToDto(doc));
    }

    private async Task RecalculateIsVerifiedAsync(ProviderProfile profile, CancellationToken ct)
    {
        var now = DateTime.UtcNow;

        var approvedTypes = await _db.VerificationDocuments
            .Where(d => d.ProviderId == profile.UserId
                        && d.Status == DocumentStatus.Approved
                        && (d.ExpiresAt == null || d.ExpiresAt > now))
            .Select(d => d.Type)
            .ToListAsync(ct);

        profile.IsVerified =
            approvedTypes.Contains(DocumentType.IdentityDocument) &&
            approvedTypes.Contains(DocumentType.ProofOfBusinessAddress);
    }

    // Read from the database on every call (not from the token) so revoking IsAdmin takes effect immediately
    private Task<bool> IsAdminAsync(string uid, CancellationToken ct) =>
        _db.Users.AnyAsync(u => u.Id == uid && u.IsAdmin, ct);

    private static string Describe(DocumentType type) => type switch
    {
        DocumentType.IdentityDocument => "identity document",
        DocumentType.ProofOfBusinessAddress => "proof of business address",
        DocumentType.TradeCertification => "trade certificate",
        DocumentType.PublicLiabilityInsurance => "insurance document",
        _ => "document"
    };
}