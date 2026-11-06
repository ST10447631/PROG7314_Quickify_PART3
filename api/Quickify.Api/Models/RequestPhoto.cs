using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Models;

/// <summary>
/// One photo a customer attached to a service request. Only the blob NAME is stored:
/// the container is private, so a photo is viewed through a short-lived SAS link, never a public URL.
/// </summary>
public class RequestPhoto
{
    [Key]
    public Guid Id { get; set; } = Guid.NewGuid();

    public Guid RequestId { get; set; }

    /// <summary>Path inside the request-photos container: {requestId}/{guid}.jpg</summary>
    [MaxLength(500)]
    public string BlobName { get; set; } = string.Empty;

    public DateTime UploadedAt { get; set; } = DateTime.UtcNow;

    public ServiceRequest Request { get; set; } = null!;
}