using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

public interface IVerificationService
{
    Task<ServiceResult<List<PendingDocumentDto>>> ListPendingAsync(string adminUid, CancellationToken ct = default);
    Task<ServiceResult<VerificationDocumentDto>> ApproveAsync(string adminUid, Guid documentId, CancellationToken ct = default);
    Task<ServiceResult<VerificationDocumentDto>> RejectAsync(string adminUid, Guid documentId, string reason, CancellationToken ct = default);
}