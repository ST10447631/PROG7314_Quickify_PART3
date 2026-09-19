using System.ComponentModel.DataAnnotations;

namespace Quickify.Api.Models;

/// <summary>
/// A service category (Plumbing, Electrical, ...). Served by GET /categories rather than
/// hard-coded in the app, so categories can change without an app update.
/// </summary>
public class ServiceCategory
{
    /// <summary>Readable slug id, e.g. "plumbing".</summary>
    [Key]
    [MaxLength(50)]
    public string Id { get; set; } = string.Empty;

    [MaxLength(60)]
    public string Name { get; set; } = string.Empty;

    /// <summary>Icon key the app maps to a drawable, e.g. "ic_plumbing".</summary>
    [MaxLength(50)]
    public string IconKey { get; set; } = string.Empty;

    /// <summary>True for trades that legally need certification.</summary>
    public bool IsRegulated { get; set; }

    /// <summary>e.g. "IOPSA" for plumbing. Null for unregulated categories.</summary>
    [MaxLength(60)]
    public string? RegulatoryBody { get; set; }

    /// <summary>
    /// Structured intake questions for this category (UD1) stored as JSON, e.g.
    /// [{"key":"water_flowing","label":"Water actively flowing?","type":"yesno"}]
    /// The app renders these as a dynamic form.
    /// </summary>
    public string IntakeQuestionsJson { get; set; } = "[]";

    public int SortOrder { get; set; }

    // ---------- Navigation ----------

    public ICollection<ServiceRequest> Requests { get; set; } = new List<ServiceRequest>();
}