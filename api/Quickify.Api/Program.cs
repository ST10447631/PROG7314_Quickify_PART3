// Quickify API - entry point
// Configures services (controllers, Swagger, logging) and the HTTP request pipeline.
// Reference: Microsoft, 2025. Tutorial: Create a controller-based web API with ASP.NET Core.
// Available at: https://learn.microsoft.com/aspnet/core/tutorials/first-web-api

var builder = WebApplication.CreateBuilder(args);

// ---------- Services ----------

// Controller-based API (endpoints live in /Controllers)
builder.Services.AddControllers();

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
});

// Console logging so request/lifecycle events show in the terminal and in Azure log stream
builder.Logging.ClearProviders();
builder.Logging.AddConsole();

var app = builder.Build();

// ---------- Pipeline ----------

// Swagger is enabled in all environments so the hosted API can be demonstrated in the video
app.UseSwagger();
app.UseSwaggerUI(options =>
{
    options.SwaggerEndpoint("/swagger/v1/swagger.json", "Quickify API v1");
    options.RoutePrefix = "swagger";
});

app.UseHttpsRedirection();

app.UseAuthorization();

app.MapControllers();

app.Logger.LogInformation("Quickify API started in {Environment} environment", app.Environment.EnvironmentName);

app.Run();