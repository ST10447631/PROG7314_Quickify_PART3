using Azure.Storage.Blobs;
using Azure.Storage.Blobs.Models;
using Azure.Storage.Sas;
using Microsoft.Extensions.Options;

namespace Quickify.Api.Services.Storage;

public class BlobService : IBlobService
{
    private readonly Lazy<BlobServiceClient> _client;
    private readonly ILogger<BlobService> _logger;

    public BlobService(IOptions<BlobStorageOptions> options, ILogger<BlobService> logger)
    {
        _logger = logger;
        var connectionString = options.Value.ConnectionString;

        // Lazy on purpose: a missing setting should fail the document endpoints with a clear
        // message, not stop the whole API from starting (quotes, requests etc. don't need blobs).
        _client = new Lazy<BlobServiceClient>(() =>
        {
            if (string.IsNullOrWhiteSpace(connectionString))
            {
                throw new InvalidOperationException(
                    "BlobStorage:ConnectionString is not configured. " +
                    "Set it with 'dotnet user-secrets' locally or as BlobStorage__ConnectionString in App Service.");
            }
            return new BlobServiceClient(connectionString);
        });
    }

    public async Task UploadAsync(string container, string blobName, Stream content, string contentType, CancellationToken ct = default)
    {
        var blob = _client.Value.GetBlobContainerClient(container).GetBlobClient(blobName);

        await blob.UploadAsync(content, new BlobUploadOptions
        {
            HttpHeaders = new BlobHttpHeaders { ContentType = contentType }
        }, ct);

        _logger.LogInformation("Uploaded blob {Blob} to container {Container}", blobName, container);
    }

    public Uri GetReadUrl(string container, string blobName, TimeSpan? lifetime = null)
    {
        var blob = _client.Value.GetBlobContainerClient(container).GetBlobClient(blobName);

        if (!blob.CanGenerateSasUri)
        {
            throw new InvalidOperationException("The connection string has no account key, so SAS links cannot be created.");
        }

        var sas = new BlobSasBuilder
        {
            BlobContainerName = container,
            BlobName = blobName,
            Resource = "b",
            // Start slightly in the past so a small clock difference doesn't make the link invalid
            StartsOn = DateTimeOffset.UtcNow.AddMinutes(-2),
            ExpiresOn = DateTimeOffset.UtcNow.Add(lifetime ?? TimeSpan.FromMinutes(15))
        };
        sas.SetPermissions(BlobSasPermissions.Read);

        return blob.GenerateSasUri(sas);
    }

    public async Task DeleteAsync(string container, string blobName, CancellationToken ct = default)
    {
        var blob = _client.Value.GetBlobContainerClient(container).GetBlobClient(blobName);
        await blob.DeleteIfExistsAsync(cancellationToken: ct);
    }
}