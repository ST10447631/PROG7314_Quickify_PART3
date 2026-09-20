namespace Quickify.Api.Helpers;

/// <summary>
/// Great-circle distance between two coordinates using the haversine formula.
/// Used to decide which providers are within travel radius of a request (proximity broadcasting).
/// Reference: Veness, C., 2022. Calculate distance, bearing and more between Latitude/Longitude points.
/// Available at: https://www.movable-type.co.uk/scripts/latlong.html
/// </summary>
public static class GeoMath
{
    private const double EarthRadiusKm = 6371.0;

    /// <summary>Distance in kilometres between two latitude/longitude points.</summary>
    public static double DistanceKm(double lat1, double lon1, double lat2, double lon2)
    {
        var dLat = ToRadians(lat2 - lat1);
        var dLon = ToRadians(lon2 - lon1);

        var a = Math.Sin(dLat / 2) * Math.Sin(dLat / 2) +
                Math.Cos(ToRadians(lat1)) * Math.Cos(ToRadians(lat2)) *
                Math.Sin(dLon / 2) * Math.Sin(dLon / 2);

        var c = 2 * Math.Atan2(Math.Sqrt(a), Math.Sqrt(1 - a));
        return EarthRadiusKm * c;
    }

    private static double ToRadians(double degrees) => degrees * Math.PI / 180.0;
}