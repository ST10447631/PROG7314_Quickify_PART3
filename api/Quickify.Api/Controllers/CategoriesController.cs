using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Service categories with their structured intake questions.
/// Categories come from the API (not hard-coded in the app) so they can change without an app update.
/// </summary>
[ApiController]
[Route("api/v1/categories")]
[Produces("application/json")]
public class CategoriesController : ControllerBase
{
    private readonly ICategoryService _categoryService;
    private readonly ILogger<CategoriesController> _logger;

    public CategoriesController(ICategoryService categoryService, ILogger<CategoriesController> logger)
    {
        _categoryService = categoryService;
        _logger = logger;
    }

    /// <summary>GET /api/v1/categories - all categories in display order.</summary>
    [HttpGet]
    [ProducesResponseType(typeof(IReadOnlyList<CategoryDto>), StatusCodes.Status200OK)]
    public async Task<IActionResult> GetAll(CancellationToken ct)
    {
        _logger.LogInformation("GET /categories requested");
        var categories = await _categoryService.GetAllAsync(ct);
        return Ok(categories);
    }

    /// <summary>GET /api/v1/categories/{id} - one category, e.g. /api/v1/categories/plumbing.</summary>
    [HttpGet("{id}")]
    [ProducesResponseType(typeof(CategoryDto), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> GetById(string id, CancellationToken ct)
    {
        _logger.LogInformation("GET /categories/{CategoryId} requested", id);
        var category = await _categoryService.GetByIdAsync(id, ct);

        if (category is null)
        {
            return NotFound(new { message = $"Category '{id}' was not found." });
        }

        return Ok(category);
    }
}