namespace Quickify.Api.Dtos;

// Data Transfer Objects - the exact shapes the API sends to the app.
// Entities are never returned directly, so the database structure stays internal.

/// <summary>One structured intake question for a category (UD1), e.g. "Is water actively flowing?".</summary>
/// <param name="Key">Stable identifier the app sends back with the answer, e.g. "water_flowing".</param>
/// <param name="Label">Question text shown to the customer.</param>
/// <param name="Type">"yesno", "select" or "text" - tells the app which input to render.</param>
/// <param name="Options">Choices for "select" questions; null otherwise.</param>
/// <param name="Required">Whether the customer must answer before submitting.</param>
public record IntakeQuestionDto(string Key, string Label, string Type, List<string>? Options, bool Required);

/// <summary>A service category as returned by GET /api/v1/categories.</summary>
public record CategoryDto(
    string Id,
    string Name,
    string IconKey,
    bool IsRegulated,
    string? RegulatoryBody,
    int SortOrder,
    List<IntakeQuestionDto> IntakeQuestions);