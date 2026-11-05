using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;
using Quickify.Api.Services.Geocoding;

namespace Quickify.Api.Services;

/// <summary>
/// Provider onboarding: business details, work area (geocoded base + radius) and offered categories.
/// Regulated categories start PendingVerification; VerificationService activates them once the trade certificate is approved.
/// </summary>
public class ProviderService : IProviderService
{
    private readonly QuickifyDbContext _db;
    private readonly IGeocodingService _geocoder;
    private readonly ILogger<ProviderService> _logger;

    public ProviderService(QuickifyDbContext db, IGeocodingService geocoder, ILogger<ProviderService> logger)
    {
        _db = db;
        _geocoder = geocoder;
        _logger = logger;
    }

    public async Task<ServiceResult<ProviderProfileDto>> GetProfileAsync(string uid, CancellationToken ct = default)
    {
        var (profile, error) = await LoadProviderAsync(uid, ct);
        if (error is not null) return error;

        return ServiceResult<ProviderProfileDto>.Ok(ToDto(profile!));
    }

    public async Task<ServiceResult<ProviderProfileDto>> UpdateProfileAsync(
        string uid, UpdateProviderProfileRequest request, CancellationToken ct = default)
    {
        var (profile, error) = await LoadProviderAsync(uid, ct);
        if (error is not null) return error;

        // 1. Validate categories exist (ids are slugs like "plumbing")
        var requestedIds = request.CategoryIds
            .Select(id => id.Trim().ToLowerInvariant())
            .Distinct()
            .ToList();

        var categories = await _db.ServiceCategories
            .Where(c => requestedIds.Contains(c.Id))
            .ToListAsync(ct);

        var unknown = requestedIds.Except(categories.Select(c => c.Id)).ToList();
        if (unknown.Count > 0)
        {
            return ServiceResult<ProviderProfileDto>.Validation($"Unknown categories: {string.Join(", ", unknown)}.");
        }

        // 2. Geocode the base address - drives the travel-radius matching
        var geo = await _geocoder.GeocodeAsync(request.BaseAddress.Trim(), ct);
        if (geo is null)
        {
            return ServiceResult<ProviderProfileDto>.Validation(
                "We couldn't find that base address. Try adding the suburb and city, e.g. 'Rondebosch, Cape Town'.");
        }

        // 3. Business details + work area
        profile!.BusinessName = request.BusinessName.Trim();
        profile.BusinessEmail = request.BusinessEmail?.Trim();
        profile.BaseSuburb = geo.Suburb;
        profile.BaseLatitude = geo.Latitude;
        profile.BaseLongitude = geo.Longitude;
        profile.ServiceRadiusKm = request.ServiceRadiusKm;

        // 4. Replace offered categories: remove unticked ones, add new ones
        var toRemove = profile.Categories.Where(pc => !requestedIds.Contains(pc.CategoryId)).ToList();
        _db.ProviderCategories.RemoveRange(toRemove);

        foreach (var category in categories)
        {
            if (profile.Categories.Any(pc => pc.CategoryId == category.Id)) continue;

            profile.Categories.Add(new ProviderCategory
            {
                ProviderId = profile.UserId,
                CategoryId = category.Id,
                Category = category,
                // Regulated trades wait for an admin to approve the trade certificate
                // (VerificationService flips them to Active). Everything else starts live.
                Status = category.IsRegulated
                    ? ProviderCategoryStatus.PendingVerification
                    : ProviderCategoryStatus.Active
            });
        }

        await _db.SaveChangesAsync(ct);

        _logger.LogInformation(
            "Provider {UserId} profile updated: {CategoryCount} categories, base {Suburb}, radius {Radius} km",
            uid, profile.Categories.Count, geo.Suburb, request.ServiceRadiusKm);

        return ServiceResult<ProviderProfileDto>.Ok(ToDto(profile));
    }

    public async Task<ServiceResult<ProviderProfileDto>> SetAvailabilityAsync(
        string uid, bool isAvailable, CancellationToken ct = default)
    {
        var (profile, error) = await LoadProviderAsync(uid, ct);
        if (error is not null) return error;

        profile!.IsAvailable = isAvailable;
        await _db.SaveChangesAsync(ct);

        _logger.LogInformation("Provider {UserId} availability set to {IsAvailable}", uid, isAvailable);
        return ServiceResult<ProviderProfileDto>.Ok(ToDto(profile));
    }

    // ---------- Helpers ----------

    /// <summary>
    /// Loads the caller's provider profile with its categories.
    /// Returns an error result if the user doesn't exist or isn't a provider.
    /// </summary>
    private async Task<(ProviderProfile? Profile, ServiceResult<ProviderProfileDto>? Error)> LoadProviderAsync(
        string uid, CancellationToken ct)
    {
        var user = await _db.Users
            .Include(u => u.ProviderProfile!)
                .ThenInclude(p => p.Categories)
                    .ThenInclude(pc => pc.Category)
            .FirstOrDefaultAsync(u => u.Id == uid, ct);

        if (user is null)
        {
            return (null, ServiceResult<ProviderProfileDto>.NotFound("User not found. Call POST /api/v1/auth/session first."));
        }

        if (user.Role != UserRole.Provider)
        {
            _logger.LogWarning("Non-provider {UserId} tried to access provider endpoints", uid);
            return (null, ServiceResult<ProviderProfileDto>.Forbidden("Only provider accounts can use this endpoint."));
        }

        // Normally created at role selection - create defensively if missing
        if (user.ProviderProfile is null)
        {
            user.ProviderProfile = new ProviderProfile
            {
                UserId = user.Id,
                BusinessName = user.DisplayName,
                BusinessEmail = user.Email
            };
        }

        return (user.ProviderProfile, null);
    }

    private static ProviderProfileDto ToDto(ProviderProfile p) => new(
        p.UserId,
        p.BusinessName,
        p.BusinessEmail,
        p.BaseSuburb,
        p.BaseLatitude,
        p.BaseLongitude,
        p.ServiceRadiusKm,
        p.IsAvailable,
        p.IsVerified,
        p.Tier,
        p.RatingMean,
        p.CompletedJobCount,
        p.Categories
            .OrderBy(pc => pc.Category?.SortOrder ?? 0)
            .Select(pc => new ProviderCategoryDto(pc.CategoryId, pc.Category?.Name ?? pc.CategoryId, pc.Status))
            .ToList());
}