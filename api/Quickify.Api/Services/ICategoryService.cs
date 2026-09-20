using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>Read access to service categories and their structured intake questions.</summary>
public interface ICategoryService
{
    /// <summary>All categories, ordered for display.</summary>
    Task<IReadOnlyList<CategoryDto>> GetAllAsync(CancellationToken ct = default);

    /// <summary>A single category by its slug id (e.g. "plumbing"), or null if it doesn't exist.</summary>
    Task<CategoryDto?> GetByIdAsync(string id, CancellationToken ct = default);
}