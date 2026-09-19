using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Models;

/// <summary>
/// One answer to a category-specific intake question (UD1),
/// e.g. QuestionKey "water_flowing", AnswerValue "yes".
/// </summary>
public class IntakeResponse
{
    [Key]
    public int Id { get; set; }

    public Guid RequestId { get; set; }

    [MaxLength(50)]
    public string QuestionKey { get; set; } = string.Empty;

    [MaxLength(250)]
    public string AnswerValue { get; set; } = string.Empty;

    // ---------- Navigation ----------

    public ServiceRequest Request { get; set; } = null!;
}