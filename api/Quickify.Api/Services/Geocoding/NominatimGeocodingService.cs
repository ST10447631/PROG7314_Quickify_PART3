using System.Globalization;
using System.Net.Http.Json;
using System.Text.Json.Serialization;

namespace Quickify.Api.Services.Geocoding;

/// <summary>
/// Geocoding via OpenStreetMap Nominatim (free, no API key or billing account).
/// Usage policy: identify the app with a User-Agent and stay under 1 request/second -
/// we only call it when a user saves an address.
/// Reference: OpenStreetMap Foundation, 2025. Nominatim Usage Policy.
/// Available at: https://operations.osmfoundation.org/policies/nominatim/
/// </summary>
public class NominatimGeocodingService : IGeocodingService
{
    private readonly HttpClient _http;
    private readonly ILogger<NominatimGeocodingService> _logger;

    public NominatimGeocodingService(HttpClient http, ILogger<NominatimGeocodingService> logger)
    {
        _http = http;
        _logger = logger;
    }

    public async Task<GeocodeResult?> GeocodeAsync(string address, CancellationToken ct = default)
    {
        // countrycodes=za keeps results in South Africa; limit=1 returns the best match only
        var url = $"search?q={Uri.EscapeDataString(address)}&format=jsonv2&addressdetails=1&limit=1&countrycodes=za";

        try
        {
            var results = await _http.GetFromJsonAsync<List<NominatimResult>>(url, ct);
            var best = results?.FirstOrDefault();

            if (best is null)
            {
                _logger.LogWarning("Nominatim found no match for the supplied address");
                return null;
            }

            // Nominatim returns coordinates as strings with '.' decimals - parse with InvariantCulture
            // so it works on machines set to a comma-decimal locale (e.g. South Africa)
            var lat = double.Parse(best.Lat, CultureInfo.InvariantCulture);
            var lng = double.Parse(best.Lon, CultureInfo.InvariantCulture);

            // Suburb naming varies by area in OpenStreetMap - take the most specific one available
            var a = best.Address;
            var suburb = a?.Suburb ?? a?.Neighbourhood ?? a?.CityDistrict ?? a?.Town ?? a?.Village ?? a?.City ?? "Unknown area";

            _logger.LogInformation("Geocoded address to suburb {Suburb}", suburb);
            return new GeocodeResult(suburb, lat, lng, best.DisplayName ?? address);
        }
        catch (Exception ex) when (ex is HttpRequestException or TaskCanceledException or FormatException)
        {
            // Network failure, timeout or unexpected format - treat as "not found" rather than crashing
            _logger.LogError(ex, "Nominatim geocoding failed");
            return null;
        }
    }

    // ---------- Nominatim JSON shape (only the fields we use) ----------

    private sealed class NominatimResult
    {
        [JsonPropertyName("lat")] public string Lat { get; set; } = "0";
        [JsonPropertyName("lon")] public string Lon { get; set; } = "0";
        [JsonPropertyName("display_name")] public string? DisplayName { get; set; }
        [JsonPropertyName("address")] public NominatimAddress? Address { get; set; }
    }

    private sealed class NominatimAddress
    {
        [JsonPropertyName("suburb")] public string? Suburb { get; set; }
        [JsonPropertyName("neighbourhood")] public string? Neighbourhood { get; set; }
        [JsonPropertyName("city_district")] public string? CityDistrict { get; set; }
        [JsonPropertyName("town")] public string? Town { get; set; }
        [JsonPropertyName("village")] public string? Village { get; set; }
        [JsonPropertyName("city")] public string? City { get; set; }
    }
}