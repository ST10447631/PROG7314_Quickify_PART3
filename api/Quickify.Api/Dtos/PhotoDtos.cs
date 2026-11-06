using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Dtos;

/// <summary>Multipart form for POST /api/v1/requests/{id}/photos.</summary>
public class UploadPhotoRequest
{
    [Required(ErrorMessage = "Choose a photo to upload.")]
    public IFormFile? File { get; set; }
}

/// <summary>Returned after a photo is stored. No link: the owner already has the file.</summary>
public record RequestPhotoDto(Guid Id, int PhotoCount);