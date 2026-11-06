using Microsoft.EntityFrameworkCore;
using Quickify.Api.Models;

namespace Quickify.Api.Data;

/// <summary>
/// EF Core database context for Quickify (Azure SQL - quickify-db).
/// Defines tables, relationships, constraints and seed data.
/// Reference: Microsoft, 2025. Relationships in EF Core.
/// Available at: https://learn.microsoft.com/ef/core/modeling/relationships
/// </summary>
public class QuickifyDbContext : DbContext
{
    public QuickifyDbContext(DbContextOptions<QuickifyDbContext> options) : base(options) { }

    public DbSet<User> Users => Set<User>();
    public DbSet<ProviderProfile> ProviderProfiles => Set<ProviderProfile>();
    public DbSet<ProviderCategory> ProviderCategories => Set<ProviderCategory>();
    public DbSet<ServiceCategory> ServiceCategories => Set<ServiceCategory>();
    public DbSet<ServiceRequest> ServiceRequests => Set<ServiceRequest>();
    public DbSet<IntakeResponse> IntakeResponses => Set<IntakeResponse>();
    public DbSet<Quote> Quotes => Set<Quote>();
    public DbSet<VerificationDocument> VerificationDocuments => Set<VerificationDocument>();
    public DbSet<JobRating> JobRatings => Set<JobRating>();
    public DbSet<RequestPhoto> RequestPhotos => Set<RequestPhoto>();

    /// <summary>Store every enum as readable text (e.g. "Pending") instead of an int.</summary>
    protected override void ConfigureConventions(ModelConfigurationBuilder builder)
    {
        builder.Properties<UserRole>().HaveConversion<string>().HaveMaxLength(20);
        builder.Properties<Urgency>().HaveConversion<string>().HaveMaxLength(20);
        builder.Properties<RequestStatus>().HaveConversion<string>().HaveMaxLength(20);
        builder.Properties<QuoteStatus>().HaveConversion<string>().HaveMaxLength(20);
        builder.Properties<ArrivalWindow>().HaveConversion<string>().HaveMaxLength(20);
        builder.Properties<ReliabilityTier>().HaveConversion<string>().HaveMaxLength(20);
        builder.Properties<ProviderCategoryStatus>().HaveConversion<string>().HaveMaxLength(30);
        builder.Properties<DocumentType>().HaveConversion<string>().HaveMaxLength(40);
        builder.Properties<DocumentStatus>().HaveConversion<string>().HaveMaxLength(20);
    }

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        base.OnModelCreating(modelBuilder);

        // ---------- User <-> ProviderProfile (one-to-one, shared key) ----------
        modelBuilder.Entity<User>()
            .HasOne(u => u.ProviderProfile)
            .WithOne(p => p.User)
            .HasForeignKey<ProviderProfile>(p => p.UserId)
            .OnDelete(DeleteBehavior.Cascade);

        modelBuilder.Entity<User>()
            .HasIndex(u => u.Email);

        // ---------- ProviderCategory (many-to-many join) ----------
        modelBuilder.Entity<ProviderCategory>(e =>
        {
            e.HasKey(pc => new { pc.ProviderId, pc.CategoryId });

            e.HasOne(pc => pc.Provider)
                .WithMany(p => p.Categories)
                .HasForeignKey(pc => pc.ProviderId)
                .OnDelete(DeleteBehavior.Cascade);

            e.HasOne(pc => pc.Category)
                .WithMany()
                .HasForeignKey(pc => pc.CategoryId)
                .OnDelete(DeleteBehavior.Restrict);
        });

        // ---------- ServiceRequest ----------
        modelBuilder.Entity<ServiceRequest>(e =>
        {
            // Restrict (not cascade) to avoid multiple cascade paths from User in SQL Server
            e.HasOne(r => r.Customer)
                .WithMany(u => u.Requests)
                .HasForeignKey(r => r.CustomerId)
                .OnDelete(DeleteBehavior.Restrict);

            e.HasOne(r => r.Category)
                .WithMany(c => c.Requests)
                .HasForeignKey(r => r.CategoryId)
                .OnDelete(DeleteBehavior.Restrict);

            // Speeds up the provider job feed (open requests by category)
            e.HasIndex(r => new { r.Status, r.CategoryId });
            e.HasIndex(r => r.CustomerId);
        });

        // ---------- IntakeResponse ----------
        modelBuilder.Entity<IntakeResponse>()
            .HasOne(i => i.Request)
            .WithMany(r => r.IntakeResponses)
            .HasForeignKey(i => i.RequestId)
            .OnDelete(DeleteBehavior.Cascade);

        // ---------- RequestPhoto (private blob container request-photos) ----------
        // Cascade is safe here: the only path to this table is through the request.
        modelBuilder.Entity<RequestPhoto>()
            .HasOne(p => p.Request)
            .WithMany(r => r.Photos)
            .HasForeignKey(p => p.RequestId)
            .OnDelete(DeleteBehavior.Cascade);

        // ---------- Quote (UD2) ----------
        modelBuilder.Entity<Quote>(e =>
        {
            e.HasOne(q => q.Request)
                .WithMany(r => r.Quotes)
                .HasForeignKey(q => q.RequestId)
                .OnDelete(DeleteBehavior.Cascade);

            e.HasOne(q => q.Provider)
                .WithMany(u => u.Quotes)
                .HasForeignKey(q => q.ProviderId)
                .OnDelete(DeleteBehavior.Restrict);

            // Database-level guarantee: one active quote per provider per request.
            // Withdrawn quotes are excluded so a provider can re-quote after withdrawing.
            e.HasIndex(q => new { q.RequestId, q.ProviderId })
                .IsUnique()
                .HasFilter("[Status] <> 'Withdrawn'");
        });

        // ---------- VerificationDocument (private to provider) ----------
        modelBuilder.Entity<VerificationDocument>(e =>
        {
            e.HasOne(d => d.Provider)
                .WithMany(p => p.Documents)
                .HasForeignKey(d => d.ProviderId)
                .OnDelete(DeleteBehavior.Cascade);

            e.HasOne(d => d.Category)
                .WithMany()
                .HasForeignKey(d => d.CategoryId)
                .OnDelete(DeleteBehavior.Restrict);
        });

        // ---------- JobRating (UD5 - double-blind) ----------
        modelBuilder.Entity<JobRating>(e =>
        {
            e.HasOne(r => r.Request)
                .WithMany()
                .HasForeignKey(r => r.RequestId)
                .OnDelete(DeleteBehavior.Cascade);

            // Restrict on both user links: the request already cascades from the
            // customer, and SQL Server rejects more than one cascade path to a table.
            e.HasOne(r => r.Rater)
                .WithMany()
                .HasForeignKey(r => r.RaterId)
                .OnDelete(DeleteBehavior.Restrict);

            e.HasOne(r => r.Ratee)
                .WithMany()
                .HasForeignKey(r => r.RateeId)
                .OnDelete(DeleteBehavior.Restrict);

            // Database-level guarantee: one rating per person per job.
            e.HasIndex(r => new { r.RequestId, r.RaterId }).IsUnique();

            // Supports recalculating a provider's mean.
            e.HasIndex(r => r.RateeId);
        });

        // ---------- Seed data ----------
        modelBuilder.Entity<ServiceCategory>().HasData(CategorySeed.Categories);
    }
}
