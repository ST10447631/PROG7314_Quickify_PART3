namespace Quickify.Api.Models;

/// <summary>
/// Join table: which categories a provider offers.
/// Regulated categories (e.g. Plumbing) stay PendingVerification until documents are approved,
/// and are excluded from matching until then.
/// </summary>
public class ProviderCategory
{
    public string ProviderId { get; set; } = string.Empty;
    public string CategoryId { get; set; } = string.Empty;

    public ProviderCategoryStatus Status { get; set; } = ProviderCategoryStatus.Active;

    // ---------- Navigation ----------

    public ProviderProfile Provider { get; set; } = null!;
    public ServiceCategory Category { get; set; } = null!;
}