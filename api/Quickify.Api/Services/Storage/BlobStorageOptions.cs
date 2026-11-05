namespace Quickify.Api.Services.Storage;

/// <summary>
/// Bound from configuration section "BlobStorage".
/// Local: dotnet user-secrets (BlobStorage:ConnectionString). Azure: App Service setting BlobStorage__ConnectionString.
/// </summary>
public class BlobStorageOptions
{
    public const string SectionName = "BlobStorage";

    public string ConnectionString { get; set; } = string.Empty;

    /// <summary>Private container for provider verification documents.</summary>
    public string Container { get; set; } = "provider-documents";

    /// <summary>Private container for customer request photos (stretch goal).</summary>
    public string PhotosContainer { get; set; } = "request-photos";
}