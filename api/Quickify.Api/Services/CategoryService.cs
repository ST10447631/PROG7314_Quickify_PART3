using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Loads categories from Azure SQL and converts the stored intake-question JSON
/// into typed DTOs the app can render as a dynamic form (UD1).
/// </summary>
public class CategoryService : ICategoryService
{
    private static readonly JsonSerializerOptions JsonOptions = new() { PropertyNameCaseInsensitive = true };

    private readonly QuickifyDbContext _db;
    private readonly ILogger<CategoryService> _logger;

    public CategoryService(QuickifyDbContext db, ILogger<CategoryService> logger)
    {
        _db = db;
        _logger = logger;
    }

    public async Task<IReadOnlyList<CategoryDto>> GetAllAsync(CancellationToken ct = default)
    {
        // AsNoTracking: read-only query, so EF doesn't need to track changes (faster)
        var categories = await _db.ServiceCategories
            .AsNoTracking()
            .OrderBy(c => c.SortOrder)
            .ToListAsync(ct);

        _logger.LogInformation("Loaded {Count} service categories", categories.Count);

        return categories.Select(ToDto).ToList();
    }

    public async Task<CategoryDto?> GetByIdAsync(string id, CancellationToken ct = default)
    {
        var category = await _db.ServiceCategories
            .AsNoTracking()
            .FirstOrDefaultAsync(c => c.Id == id, ct);

        if (category is null)
        {
            _logger.LogWarning("Category {CategoryId} not found", id);
            return null;
        }

        return ToDto(category);
    }

    /// <summary>Maps the entity to its DTO, parsing the intake questions JSON.</summary>
    private CategoryDto ToDto(ServiceCategory category) => new(
        category.Id,
        category.Name,
        category.IconKey,
        category.IsRegulated,
        category.RegulatoryBody,
        category.SortOrder,
        ParseQuestions(category));

    /// <summary>
    /// Deserialises the stored JSON. A malformed value is logged and returned as an empty list
    /// so one bad category can't break the whole endpoint.
    /// </summary>
    private List<IntakeQuestionDto> ParseQuestions(ServiceCategory category)
    {
        try
        {
            return JsonSerializer.Deserialize<List<IntakeQuestionDto>>(category.IntakeQuestionsJson, JsonOptions)
                   ?? new List<IntakeQuestionDto>();
        }
        catch (JsonException ex)
        {
            _logger.LogError(ex, "Invalid intake questions JSON for category {CategoryId}", category.Id);
            return new List<IntakeQuestionDto>();
        }
    }
}