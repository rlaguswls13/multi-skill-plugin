package com.msp.net.geoutm;

/**
 * WGS-84 Latitude/Longitude <-> UTM (Universal Transverse Mercator) bidirectional converter.
 */
public final class UtmWgs84Converter {

    private static final double A = 6378137.0;
    private static final double F = 1.0 / 298.257223563;
    private static final double E2 = F * (2.0 - F);
    private static final double E_PRIME2 = E2 / (1.0 - E2);
    private static final double K0 = 0.9996;

    public record UtmCoord(int zone, char hemisphere, double easting, double northing) {
    }

    public record LatLon(double latitude, double longitude) {
    }

    private UtmWgs84Converter() {
    }

    public static UtmCoord toUtm(double latDeg, double lonDeg) {
        if (latDeg < -80.0 || latDeg > 84.0) {
            throw new IllegalArgumentException("UTM latitude must be in [-80, 84]: " + latDeg);
        }
        int zone = (int) Math.floor((lonDeg + 180.0) / 6.0) + 1;
        if (zone > 60) zone = 60;
        double lonOrigin = (zone - 1) * 6.0 - 180.0 + 3.0;

        double lat = Math.toRadians(latDeg);
        double lon = Math.toRadians(lonDeg);
        double lon0 = Math.toRadians(lonOrigin);

        double sinLat = Math.sin(lat);
        double cosLat = Math.cos(lat);
        double tanLat = Math.tan(lat);

        double n = A / Math.sqrt(1.0 - E2 * sinLat * sinLat);
        double t = tanLat * tanLat;
        double c = E_PRIME2 * cosLat * cosLat;
        double a = cosLat * (lon - lon0);

        double m = A * ((1.0 - E2 / 4.0 - 3.0 * E2 * E2 / 64.0 - 5.0 * E2 * E2 * E2 / 256.0) * lat
                - (3.0 * E2 / 8.0 + 3.0 * E2 * E2 / 32.0 + 45.0 * E2 * E2 * E2 / 1024.0) * Math.sin(2 * lat)
                + (15.0 * E2 * E2 / 256.0 + 45.0 * E2 * E2 * E2 / 1024.0) * Math.sin(4 * lat)
                - (35.0 * E2 * E2 * E2 / 3072.0) * Math.sin(6 * lat));

        double easting = K0 * n * (a + (1.0 - t + c) * a * a * a / 6.0
                + (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * E_PRIME2) * Math.pow(a, 5) / 120.0) + 500000.0;

        double northing = K0 * (m + n * tanLat * (a * a / 2.0
                + (5.0 - t + 9.0 * c + 4.0 * c * c) * Math.pow(a, 4) / 24.0
                + (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * E_PRIME2) * Math.pow(a, 6) / 720.0));

        char hemi = latDeg >= 0 ? 'N' : 'S';
        if (latDeg < 0) {
            northing += 10_000_000.0;
        }
        return new UtmCoord(zone, hemi, easting, northing);
    }

    public static LatLon toWgs84(UtmCoord utm) {
        double x = utm.easting() - 500000.0;
        double y = utm.hemisphere() == 'S' ? utm.northing() - 10_000_000.0 : utm.northing();
        double lonOrigin = (utm.zone() - 1) * 6.0 - 180.0 + 3.0;

        double e1 = (1.0 - Math.sqrt(1.0 - E2)) / (1.0 + Math.sqrt(1.0 - E2));
        double m = y / K0;
        double mu = m / (A * (1.0 - E2 / 4.0 - 3.0 * E2 * E2 / 64.0 - 5.0 * E2 * E2 * E2 / 256.0));

        double phi1 = mu
                + (3.0 * e1 / 2.0 - 27.0 * Math.pow(e1, 3) / 32.0) * Math.sin(2 * mu)
                + (21.0 * e1 * e1 / 16.0 - 55.0 * Math.pow(e1, 4) / 32.0) * Math.sin(4 * mu)
                + (151.0 * Math.pow(e1, 3) / 96.0) * Math.sin(6 * mu);

        double sinP = Math.sin(phi1);
        double cosP = Math.cos(phi1);
        double tanP = Math.tan(phi1);

        double n1 = A / Math.sqrt(1.0 - E2 * sinP * sinP);
        double t1 = tanP * tanP;
        double c1 = E_PRIME2 * cosP * cosP;
        double r1 = A * (1.0 - E2) / Math.pow(1.0 - E2 * sinP * sinP, 1.5);
        double d = x / (n1 * K0);

        double latRad = phi1 - (n1 * tanP / r1) * (d * d / 2.0
                - (5.0 + 3.0 * t1 + 10.0 * c1 - 4.0 * c1 * c1 - 9.0 * E_PRIME2) * Math.pow(d, 4) / 24.0
                + (61.0 + 90.0 * t1 + 298.0 * c1 + 45.0 * t1 * t1 - 252.0 * E_PRIME2 - 3.0 * c1 * c1) * Math.pow(d, 6) / 720.0);

        double lonRad = Math.toRadians(lonOrigin) + (d
                - (1.0 + 2.0 * t1 + c1) * Math.pow(d, 3) / 6.0
                + (5.0 - 2.0 * c1 + 28.0 * t1 - 3.0 * c1 * c1 + 8.0 * E_PRIME2 + 24.0 * t1 * t1) * Math.pow(d, 5) / 120.0) / cosP;

        return new LatLon(Math.toDegrees(latRad), Math.toDegrees(lonRad));
    }
}
