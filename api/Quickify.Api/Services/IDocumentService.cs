using Quickify.Api.Dtos;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

public interface IDocumentService
{
    Task<ServiceResult<VerificationDocumentDto>> UploadAsync(
        string uid, IFormFile file, DocumentType type, string? categoryId, CancellationToken ct = default);

    Task<ServiceResult<List<VerificationDocumentDto>>> ListMineAsync(string uid, CancellationToken ct = default);
}