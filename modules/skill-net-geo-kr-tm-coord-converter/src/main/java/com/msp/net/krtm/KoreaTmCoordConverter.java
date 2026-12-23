package com.msp.net.krtm;

/**
 * Bidirectional Transverse Mercator converter between WGS-84 (lat/lon) and
 * Korea 2000 Central Belt TM ({@code EPSG:5186}: GRS80, lat0=38N, lon0=127E, E0=200000m, N0=600000m, k0=1.0).
 */
public final class KoreaTmCoordConverter {

    private static final double A = 6378137.0;
    private static final double F = 1.0 / 298.257222101; // GRS80
    private static final double E2 = 2.0 * F - F * F;
    private static final double EP2 = E2 / (1.0 - E2);

    private static final double LAT0 = Math.toRadians(38.0);
    private static final double LON0 = Math.toRadians(127.0);
    private static final double K0 = 1.0;
    private static final double FALSE_EASTING = 200_000.0;
    private static final double FALSE_NORTHING = 600_000.0;
    private static final double M0 = meridionalArc(LAT0);

    public record TmCoord(double eastingX, double northingY) {}

    public record Wgs84Coord(double latitude, double longitude) {}

    private KoreaTmCoordConverter() {
    }

    public static TmCoord toEpsg5186(double latitudeDeg, double longitudeDeg) {
        double phi = Math.toRadians(latitudeDeg);
        double lam = Math.toRadians(longitudeDeg);
        double sinPhi = Math.sin(phi);
        double cosPhi = Math.cos(phi);
        double tanPhi = Math.tan(phi);

        double n = A / Math.sqrt(1.0 - E2 * sinPhi * sinPhi);
        double t = tanPhi * tanPhi;
        double c = EP2 * cosPhi * cosPhi;
        double a = cosPhi * (lam - LON0);
        double m = meridionalArc(phi);

        double easting = FALSE_EASTING + K0 * n * (
                a
                + (1.0 - t + c) * Math.pow(a, 3) / 6.0
                + (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * EP2) * Math.pow(a, 5) / 120.0
        );
        double northing = FALSE_NORTHING + K0 * (
                m - M0 + n * tanPhi * (
                        a * a / 2.0
                        + (5.0 - t + 9.0 * c + 4.0 * c * c) * Math.pow(a, 4) / 24.0
                        + (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * EP2) * Math.pow(a, 6) / 720.0
                )
        );
        return new TmCoord(easting, northing);
    }

    public static Wgs84Coord fromEpsg5186(double eastingX, double northingY) {
        double x = eastingX - FALSE_EASTING;
        double y = northingY - FALSE_NORTHING;
        double m = M0 + y / K0;

        double e1 = (1.0 - Math.sqrt(1.0 - E2)) / (1.0 + Math.sqrt(1.0 - E2));
        double mu = m / (A * (1.0 - E2 / 4.0 - 3.0 * E2 * E2 / 64.0 - 5.0 * Math.pow(E2, 3) / 256.0));
        double phi1 = mu
                + (3.0 * e1 / 2.0 - 27.0 * Math.pow(e1, 3) / 32.0) * Math.sin(2.0 * mu)
                + (21.0 * e1 * e1 / 16.0 - 55.0 * Math.pow(e1, 4) / 32.0) * Math.sin(4.0 * mu)
                + (151.0 * Math.pow(e1, 3) / 96.0) * Math.sin(6.0 * mu);

        double sin1 = Math.sin(phi1);
        double cos1 = Math.cos(phi1);
        double tan1 = Math.tan(phi1);
        double n1 = A / Math.sqrt(1.0 - E2 * sin1 * sin1);
        double r1 = A * (1.0 - E2) / Math.pow(1.0 - E2 * sin1 * sin1, 1.5);
        double t1 = tan1 * tan1;
        double c1 = EP2 * cos1 * cos1;
        double d = x / (n1 * K0);

        double lat = phi1 - (n1 * tan1 / r1) * (
                d * d / 2.0
                - (5.0 + 3.0 * t1 + 10.0 * c1 - 4.0 * c1 * c1 - 9.0 * EP2) * Math.pow(d, 4) / 24.0
                + (61.0 + 90.0 * t1 + 298.0 * c1 + 45.0 * t1 * t1 - 252.0 * EP2 - 3.0 * c1 * c1) * Math.pow(d, 6) / 720.0
        );
        double lon = LON0 + (
                d
                - (1.0 + 2.0 * t1 + c1) * Math.pow(d, 3) / 6.0
                + (5.0 - 2.0 * c1 + 28.0 * t1 - 3.0 * c1 * c1 + 8.0 * EP2 + 24.0 * t1 * t1) * Math.pow(d, 5) / 120.0
        ) / cos1;

        return new Wgs84Coord(Math.toDegrees(lat), Math.toDegrees(lon));
    }

    private static double meridionalArc(double phi) {
        return A * (
                (1.0 - E2 / 4.0 - 3.0 * E2 * E2 / 64.0 - 5.0 * Math.pow(E2, 3) / 256.0) * phi
                - (3.0 * E2 / 8.0 + 3.0 * E2 * E2 / 32.0 + 45.0 * Math.pow(E2, 3) / 1024.0) * Math.sin(2.0 * phi)
                + (15.0 * E2 * E2 / 256.0 + 45.0 * Math.pow(E2, 3) / 1024.0) * Math.sin(4.0 * phi)
                - (35.0 * Math.pow(E2, 3) / 3072.0) * Math.sin(6.0 * phi)
        );
    }
}
