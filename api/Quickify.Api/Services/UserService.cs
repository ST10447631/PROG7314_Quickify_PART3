using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Creates and loads Quickify user accounts keyed by Firebase UID.
/// </summary>
public class UserService : IUserService
{
    private readonly QuickifyDbContext _db;
    private readonly ILogger<UserService> _logger;

    public UserService(QuickifyDbContext db, ILogger<UserService> logger)
    {
        _db = db;
        _logger = logger;
    }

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
}