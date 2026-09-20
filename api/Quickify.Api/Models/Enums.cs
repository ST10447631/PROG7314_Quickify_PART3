namespace Quickify.Api.Models;

// Fixed value sets used across the domain.
// Stored as strings in the database (configured in QuickifyDbContext) so the tables stay readable.

/// <summary>Account type, chosen once after first sign-in and never changed.</summary>
public enum UserRole
{
    Customer,
    Provider
}

/// <summary>How urgent the customer's request is - drives broadcast priority.</summary>
public enum Urgency
{
    Emergency,
    SameDay,
    Flexible
}

/// <summary>
/// Job lifecycle state machine (UD3).
/// Requested -> Quoted -> Accepted -> Confirmed -> EnRoute -> Completed
/// Cancelled / Expired are terminal side-exits.
/// </summary>
public enum RequestStatus
{
    Requested,
    Quoted,
    Accepted,
    Confirmed,
    EnRoute,
    Completed,
    Cancelled,
    Expired
}

/// <summary>State of an individual provider quote (UD2).</summary>
public enum QuoteStatus
{
    Pending,
    Accepted,
    Rejected,
    Withdrawn
}

/// <summary>When the provider says they can arrive.</summary>
public enum ArrivalWindow
{
    Within1Hour,
    Within3Hours,
    Today,
    Tomorrow
}

/// <summary>Provider reliability tier - Bronze for new providers.</summary>
public enum ReliabilityTier
{
    Bronze,
    Silver,
    Gold
}

/// <summary>Whether a provider can receive jobs in a category (regulated trades need verification).</summary>
public enum ProviderCategoryStatus
{
    Active,
    PendingVerification
}

/// <summary>Kinds of document a provider uploads during onboarding.</summary>
public enum DocumentType
{
    IdentityDocument,
    ProofOfBusinessAddress,
    TradeCertification,
    PublicLiabilityInsurance
}

/// <summary>Review state of an uploaded verification document.</summary>
public enum DocumentStatus
{
    Pending,
    Approved,
    Rejected,
    Expired
}