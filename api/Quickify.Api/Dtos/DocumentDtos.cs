using System.ComponentModel.DataAnnotations;
using Quickify.Api.Models;

namespace Quickify.Api.Dtos;

/// <summary>Multipart form for POST /api/v1/provider/documents.</summary>
public class UploadDocumentRequest
{
    [Required(ErrorMessage = "Choose a file to upload.")]
    public IFormFile? File { get; set; }

    [Required(ErrorMessage = "Document type is required.")]
    public DocumentType? Type { get; set; }

    /// <summary>Required when Type is TradeCertification, e.g. "plumbing".</summary>
    public string? CategoryId { get; set; }
}

/// <summary>Reject needs a reason so the provider knows what to fix.</summary>
public class RejectDocumentRequest
{
    [Required(ErrorMessage = "A rejection reason is required.")]
    [StringLength(250, MinimumLength = 3, ErrorMessage = "Reason must be 3-250 characters.")]
    public string Reason { get; set; } = string.Empty;
}

/// <summary>What a provider sees about their own documents. Never contains a file link.</summary>
public record VerificationDocumentDto(
    Guid Id,
    DocumentType Type,
    string? CategoryId,
    string FileName,
    DocumentStatus Status,
    string? ReviewNotes,
    DateTime UploadedAt,
    DateTime? ReviewedAt,
    DateTime? ExpiresAt);

/// <summary>What the admin reviewer sees, including a 15-minute link to view the file.</summary>
public record PendingDocumentDto(
    Guid Id,
    string ProviderId,
    string BusinessName,
    DocumentType Type,
    string? CategoryId,
    string FileName,
    DateTime UploadedAt,
    string ReadUrl);