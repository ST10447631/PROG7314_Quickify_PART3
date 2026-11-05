using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;
using Quickify.Api.Services.Geocoding;

namespace Quickify.Api.Services;

/// <summary>
/// Creates and manages Quickify user accounts keyed by Firebase UID:
/// first-sign-in provisioning, one-time role selection, Settings and the default address.
/// </summary>
public class UserService : IUserService
{
    private const string NotRegisteredMessage = "User not found. Call POST /api/v1/auth/session first.";

    private readonly QuickifyDbContext _db;
    private readonly IGeocodingService _geocoder;
    private readonly ILogger<UserService> _logger;

    public UserService(QuickifyDbContext db, IGeocodingService geocoder, ILogger<UserService> logger)
    {
        _db = db;
        _geocoder = geocoder;
        _logger = logger;
    }

    // ---------- Session ----------

    public async Task<(User User, bool IsNew)> EnsureUserAsync(
        string uid, string email, string displayName, CancellationToken ct = default)
    {
        var existing = await _db.Users.FirstOrDefaultAsync(u => u.Id == uid, ct);
        if (existing is not null)
        {
            // Keep the email in sync if the user changed it in their Google account
            if (!string.IsNullOrWhiteSpace(email) && existing.Email != email)
            {
                existing.Email = email;
                await _db.SaveChangesAsync(ct);
            }

            _logger.LogInformation("Session started for existing user {UserId}", uid);
            return (existing, false);
        }

        var user = new User
        {
            Id = uid,
            Email = email,
            // Fall back to the part before @ if the token has no display name
            DisplayName = string.IsNullOrWhiteSpace(displayName) ? email.Split('@')[0] : displayName,
            CreatedAt = DateTime.UtcNow
        };

        _db.Users.Add(user);

        try
        {
            await _db.SaveChangesAsync(ct);
        }
        catch (DbUpdateException)
        {
            // Two simultaneous first sign-ins can race to insert the same UID - load the winner's row instead
            _db.Entry(user).State = EntityState.Detached;
            var winner = await _db.Users.FirstAsync(u => u.Id == uid, ct);
            _logger.LogWarning("Concurrent first sign-in for {UserId} - using existing row", uid);
            return (winner, false);
        }

        _logger.LogInformation("Created new user {UserId} ({Email})", uid, email);
        return (user, true);
    }

    // ---------- Profile / Settings ----------

    public async Task<ServiceResult<UserProfileDto>> GetProfileAsync(string uid, CancellationToken ct = default)
    {
        var user = await _db.Users.AsNoTracking().FirstOrDefaultAsync(u => u.Id == uid, ct);
        if (user is null)
        {
            _logger.LogWarning("Profile requested for unknown user {UserId}", uid);
            return ServiceResult<UserProfileDto>.NotFound(NotRegisteredMessage);
        }

        return ServiceResult<UserProfileDto>.Ok(ToProfileDto(user));
    }

    public async Task<ServiceResult<UserProfileDto>> SetRoleAsync(string uid, UserRole role, CancellationToken ct = default)
    {
        var user = await _db.Users
            .Include(u => u.ProviderProfile)
            .FirstOrDefaultAsync(u => u.Id == uid, ct);

        if (user is null)
        {
            return ServiceResult<UserProfileDto>.NotFound(NotRegisteredMessage);
        }

        // Same role again = no-op (safe if the app retries the call)
        if (user.Role == role)
        {
            return ServiceResult<UserProfileDto>.Ok(ToProfileDto(user));
        }

        // Role is permanent once chosen (design doc: "This can't be changed later")
        if (user.Role is not null)
        {
            _logger.LogWarning("User {UserId} tried to change role from {OldRole} to {NewRole}", uid, user.Role, role);
            return ServiceResult<UserProfileDto>.Conflict($"Role is already set to {user.Role} and cannot be changed.");
        }

        user.Role = role;

        // Providers get an empty business profile, completed later in provider onboarding
        if (role == UserRole.Provider && user.ProviderProfile is null)
        {
            user.ProviderProfile = new ProviderProfile
            {
                UserId = user.Id,
                BusinessName = user.DisplayName,
                BusinessEmail = user.Email
            };
        }

        await _db.SaveChangesAsync(ct);
        _logger.LogInformation("User {UserId} selected role {Role}", uid, role);

        return ServiceResult<UserProfileDto>.Ok(ToProfileDto(user));
    }

    public async Task<ServiceResult<UserProfileDto>> UpdateProfileAsync(
        string uid, UpdateProfileRequest request, CancellationToken ct = default)
    {
        var user = await _db.Users.FirstOrDefaultAsync(u => u.Id == uid, ct);
        if (user is null)
        {
            return ServiceResult<UserProfileDto>.NotFound(NotRegisteredMessage);
        }

        // Only apply fields the app actually sent
        if (request.DisplayName is not null) user.DisplayName = request.DisplayName.Trim();
        if (request.Phone is not null) user.Phone = NormalisePhone(request.Phone);
        if (request.Language is not null) user.Language = request.Language;
        if (request.JobAlertsEnabled is not null) user.JobAlertsEnabled = request.JobAlertsEnabled.Value;
        if (request.MarketingNotificationsEnabled is not null) user.MarketingNotificationsEnabled = request.MarketingNotificationsEnabled.Value;
        if (request.BiometricEnabled is not null) user.BiometricEnabled = request.BiometricEnabled.Value;
if (request.FcmToken is not null) user.FcmToken = request.FcmToken.Trim();
        await _db.SaveChangesAsync(ct);
        _logger.LogInformation("Settings updated for user {UserId}", uid);

        return ServiceResult<UserProfileDto>.Ok(ToProfileDto(user));
    }

    // ---------- Address ----------

    public async Task<ServiceResult<UserProfileDto>> SetAddressAsync(
        string uid, SetAddressRequest request, CancellationToken ct = default)
    {
        var user = await _db.Users.FirstOrDefaultAsync(u => u.Id == uid, ct);
        if (user is null)
        {
            return ServiceResult<UserProfileDto>.NotFound(NotRegisteredMessage);
        }

        var geo = await _geocoder.GeocodeAsync(request.Address.Trim(), ct);
        if (geo is null)
        {
            return ServiceResult<UserProfileDto>.Validation(
                "We couldn't find that address. Try adding the suburb and city, e.g. '14 Main Road, Claremont, Cape Town'.");
        }

        user.DefaultAddressLabel = request.Label;
        user.DefaultAddress = request.Address.Trim();   // exact address - only released after a job is confirmed
        user.DefaultSuburb = geo.Suburb;                // shown to providers before confirmation
        user.DefaultLatitude = geo.Latitude;
        user.DefaultLongitude = geo.Longitude;

        await _db.SaveChangesAsync(ct);

        // Privacy: log the suburb only, never the full street adgit checkout main
                                                                 git pull origin maindress
        _logger.LogInformation("Default address saved for user {UserId} in {Suburb}", uid, geo.Suburb);

        return ServiceResult<UserProfileDto>.Ok(ToProfileDto(user));
    }

    // ---------- Helpers ----------

    /// <summary>Stores SA numbers in one format: 0821234567 -> +27821234567.</summary>
    private static string NormalisePhone(string phone) =>
        phone.StartsWith('0') ? "+27" + phone[1..] : phone;

    private static UserProfileDto ToProfileDto(User user) => new(
        user.Id,
        user.Email,
        user.DisplayName,
        user.Role,
        user.Phone,
        user.Language,
        user.JobAlertsEnabled,
        user.MarketingNotificationsEnabled,
        user.BiometricEnabled,
        user.DefaultAddress is null
            ? null
            : new AddressDto(user.DefaultAddressLabel, user.DefaultAddress, user.DefaultSuburb,
                user.DefaultLatitude, user.DefaultLongitude),
        user.CreatedAt);
}