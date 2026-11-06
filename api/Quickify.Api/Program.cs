// Quickify API - entry point
// Configures services (controllers, database, Firebase auth, geocoding, Swagger, logging) and the HTTP pipeline.
// Reference: Microsoft, 2025. Tutorial: Create a controller-based web API with ASP.NET Core.
// Available at: https://learn.microsoft.com/aspnet/core/tutorials/first-web-api

using System.Text.Json.Serialization;
using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.EntityFrameworkCore;
using Microsoft.IdentityModel.Tokens;
using Microsoft.OpenApi;
using Quickify.Api.Data;
using Quickify.Api.Services;
using Quickify.Api.Services.Geocoding;
using Quickify.Api.Services.Storage;
using FirebaseAdmin;
using Google.Apis.Auth.OAuth2;

var builder = WebApplication.CreateBuilder(args);

// ---------- Services ----------

// Controllers + JSON: send enums as readable text ("Pending") instead of numbers
builder.Services.AddControllers()
    .AddJsonOptions(options =>
        options.JsonSerializerOptions.Converters.Add(new JsonStringEnumConverter()));

// Consistent RFC 7807 error bodies for unhandled exceptions (used by UseExceptionHandler below)
builder.Services.AddProblemDetails();

// Database - Azure SQL (quickify-db) via EF Core.
// The connection string is NEVER stored in appsettings.json:
//   local  -> dotnet user-secrets
//   Azure  -> App Service > Configuration > Connection strings
var connectionString = builder.Configuration.GetConnectionString("QuickifyDb");
if (string.IsNullOrWhiteSpace(connectionString))
{
    throw new InvalidOperationException(
        "Connection string 'QuickifyDb' is not configured. " +
        "Set it with 'dotnet user-secrets' locally or in App Service configuration on Azure.");
}

builder.Services.AddDbContext<QuickifyDbContext>(options =>
    options.UseSqlServer(connectionString, sql =>
        // Retry transient failures - the free Azure SQL tier auto-pauses and takes a few seconds to wake
        sql.EnableRetryOnFailure(maxRetryCount: 5, maxRetryDelay: TimeSpan.FromSeconds(10), errorNumbersToAdd: null)));

// Authentication - Firebase ID tokens (Google SSO) validated as JWT bearer tokens.
// Reference: Google, 2025. Verify ID tokens using a third-party JWT library.
// Available at: https://firebase.google.com/docs/auth/admin/verify-id-tokens
var firebaseProjectId = builder.Configuration["Firebase:ProjectId"];
if (string.IsNullOrWhiteSpace(firebaseProjectId))
{
    throw new InvalidOperationException("Firebase:ProjectId is not configured in appsettings.json.");
}

builder.Services
    .AddAuthentication(JwtBearerDefaults.AuthenticationScheme)
    .AddJwtBearer(options =>
    {
        options.Authority = $"https://securetoken.google.com/{firebaseProjectId}";
        options.MapInboundClaims = false; // keep Firebase claim names ("sub", "email", "name")
        options.TokenValidationParameters = new TokenValidationParameters
        {
            ValidateIssuer = true,
            ValidIssuer = $"https://securetoken.google.com/{firebaseProjectId}",
            ValidateAudience = true,
            ValidAudience = firebaseProjectId,
            ValidateLifetime = true,
            NameClaimType = "name"
        };
    });

builder.Services.AddAuthorization();

// Geocoding - OpenStreetMap Nominatim via a typed HttpClient.
// Nominatim's usage policy requires a User-Agent that identifies the application.
builder.Services.AddHttpClient<IGeocodingService, NominatimGeocodingService>(client =>
{
    client.BaseAddress = new Uri("https://nominatim.openstreetmap.org/");
    client.DefaultRequestHeaders.UserAgent.ParseAdd("QuickifyApi/1.0 (PROG7314 student project)");
    client.Timeout = TimeSpan.FromSeconds(10);
});

// Business services (scoped = one instance per HTTP request, sharing that request's DbContext)
builder.Services.AddScoped<ICategoryService, CategoryService>();
builder.Services.AddScoped<IUserService, UserService>();
builder.Services.AddScoped<IProviderService, ProviderService>();
builder.Services.AddScoped<IRequestService, RequestService>();
builder.Services.AddScoped<IQuoteService, QuoteService>();
builder.Services.AddScoped<IProviderFeedService, ProviderFeedService>();
builder.Services.AddScoped<ILifecycleService, LifecycleService>();
builder.Services.AddScoped<IReliabilityService, ReliabilityService>();
builder.Services.AddScoped<IRatingService, RatingService>();
builder.Services.AddScoped<IPushNotificationService, PushNotificationService>();
// Blob storage - PRIVATE containers. Connection string comes from user-secrets (local) / App Service settings (Azure), never from the repo.
builder.Services.Configure<BlobStorageOptions>(builder.Configuration.GetSection(BlobStorageOptions.SectionName));
builder.Services.AddSingleton<IBlobService, BlobService>();
builder.Services.AddScoped<IDocumentService, DocumentService>();
builder.Services.AddScoped<IVerificationService, VerificationService>();
builder.Services.AddScoped<IRequestPhotoService, RequestPhotoService>();
// Initialize Firebase Admin for push notifications
var firebaseKeyPath = Path.Combine(builder.Environment.ContentRootPath, "firebase-service-account.json");
if (File.Exists(firebaseKeyPath))
{
    FirebaseApp.Create(new AppOptions()
    {
        Credential = GoogleCredential.FromFile(firebaseKeyPath)
    });
}


// Swagger / OpenAPI - interactive documentation used for testing and for Person 3's integration
builder.Services.AddEndpointsApiExplorer();
builder.Services.AddSwaggerGen(options =>
{
    options.SwaggerDoc("v1", new()
    {
        Title = "Quickify API",
        Version = "v1",
        Description = "REST API for the Quickify on-demand service request app (PROG7314 POE)"
    });

    // "Authorize" button - paste a Firebase ID token to call protected endpoints
    options.AddSecurityDefinition("Bearer", new OpenApiSecurityScheme
    {
        Type = SecuritySchemeType.Http,
        Scheme = "bearer",
        BearerFormat = "JWT",
        In = ParameterLocation.Header,
        Description = "Paste a Firebase ID token (without the word 'Bearer')."
    });
    options.AddSecurityRequirement(document => new OpenApiSecurityRequirement
    {
        [new OpenApiSecuritySchemeReference("Bearer", document)] = []
    });
});

// Console logging so request/lifecycle events show in the terminal and in Azure log stream
builder.Logging.ClearProviders();
builder.Logging.AddConsole();

var app = builder.Build();

// ---------- Pipeline ----------

// Global error handler: unexpected exceptions become a clean JSON 500 (no stack traces leaked)
app.UseExceptionHandler();

// Swagger is enabled in all environments so the hosted API can be demonstrated in the video
app.UseSwagger();
app.UseSwaggerUI(options =>
{
    options.SwaggerEndpoint("/swagger/v1/swagger.json", "Quickify API v1");
    options.RoutePrefix = "swagger";
});

app.UseHttpsRedirection();

// Order matters: authenticate (who are you?) before authorize (are you allowed?)
app.UseAuthentication();
app.UseAuthorization();

app.MapControllers();

app.Logger.LogInformation("Quickify API started in {Environment} environment (Firebase project {ProjectId})",
    app.Environment.EnvironmentName, firebaseProjectId);

app.Run();