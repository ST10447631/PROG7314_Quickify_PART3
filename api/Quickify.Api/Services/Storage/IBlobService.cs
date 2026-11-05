namespace Quickify.Api.Services.Storage;

/// <summary>
/// Thin wrapper over Azure Blob Storage. The container is a parameter so provider
/// documents and customer photos share the same code.
/// </summary>
public interface IBlobService
{
    Task UploadAsync(string container, string blobName, Stream content, string contentType, CancellationToken ct = default);

    /// <summary>Short-lived read-only SAS link. Containers are private, so this is the only way to view a file.</summary>
    Uri GetReadUrl(string container, string blobName, TimeSpan? lifetime = null);

    Task DeleteAsync(string container, string blobName, CancellationToken ct = default);
}