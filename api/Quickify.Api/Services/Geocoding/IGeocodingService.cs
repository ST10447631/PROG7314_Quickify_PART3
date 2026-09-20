namespace Quickify.Api.Services.Geocoding;

/// <summary>Result of turning a street address into map coordinates.</summary>
public record GeocodeResult(string Suburb, double Latitude, double Longitude, string FormattedAddress);

/// <summary>
/// Address -> coordinates + suburb. Kept behind an interface (as promised in the Part 1 design)
/// so the provider can be swapped (e.g. Nominatim -> Google Maps) by changing one line in Program.cs.
/// </summary>
public interface IGeocodingService
{
    /// <summary>Returns null if the address can't be found or the geocoder is unavailable.</summary>
    Task<GeocodeResult?> GeocodeAsync(string address, CancellationToken ct = default);
}