package com.msp.net.vincenty;

/**
 * WGS-84 ellipsoid inverse Vincenty formula computing millimeter-precision geodesic distance
 * and initial/final azimuth bearings between two latitude/longitude points.
 */
public final class VincentyEllipsoidDistance {

    private static final double A = 6_378_137.0;
    private static final double F = 1.0 / 298.257223563;
    private static final double B = (1.0 - F) * A;

    public record GeodesicResult(double distanceMeters, double initialBearingDegrees, double finalBearingDegrees, boolean converged) {}

    private VincentyEllipsoidDistance() {}

    public static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        return inverse(lat1, lon1, lat2, lon2).distanceMeters();
    }

    public static GeodesicResult inverse(double lat1Deg, double lon1Deg, double lat2Deg, double lon2Deg) {
        if (lat1Deg < -90 || lat1Deg > 90 || lat2Deg < -90 || lat2Deg > 90
                || lon1Deg < -180 || lon1Deg > 180 || lon2Deg < -180 || lon2Deg > 180) {
            throw new IllegalArgumentException("Invalid lat/lon coordinates");
        }
        if (lat1Deg == lat2Deg && lon1Deg == lon2Deg) {
            return new GeodesicResult(0.0, 0.0, 0.0, true);
        }

        double phi1 = Math.toRadians(lat1Deg);
        double phi2 = Math.toRadians(lat2Deg);
        double L = Math.toRadians(lon2Deg - lon1Deg);

        double u1 = Math.atan((1.0 - F) * Math.tan(phi1));
        double u2 = Math.atan((1.0 - F) * Math.tan(phi2));
        double sinU1 = Math.sin(u1), cosU1 = Math.cos(u1);
        double sinU2 = Math.sin(u2), cosU2 = Math.cos(u2);

        double lambda = L;
        double lambdaPrev;
        int iter = 0;
        double sinSigma = 0, cosSigma = 0, sigma = 0, sinAlpha = 0, cosSqAlpha = 0, cos2SigmaM = 0;

        do {
            double sinLambda = Math.sin(lambda);
            double cosLambda = Math.cos(lambda);
            sinSigma = Math.hypot(cosU2 * sinLambda, cosU1 * sinU2 - sinU1 * cosU2 * cosLambda);
            if (sinSigma == 0.0) {
                return new GeodesicResult(0.0, 0.0, 0.0, true);
            }
            cosSigma = sinU1 * sinU2 + cosU1 * cosU2 * cosLambda;
            sigma = Math.atan2(sinSigma, cosSigma);
            sinAlpha = cosU1 * cosU2 * sinLambda / sinSigma;
            cosSqAlpha = 1.0 - sinAlpha * sinAlpha;
            cos2SigmaM = (cosSqAlpha == 0.0) ? 0.0 : (cosSigma - 2.0 * sinU1 * sinU2 / cosSqAlpha);
            double C = F / 16.0 * cosSqAlpha * (4.0 + F * (4.0 - 3.0 * cosSqAlpha));
            lambdaPrev = lambda;
            lambda = L + (1.0 - C) * F * sinAlpha
                    * (sigma + C * sinSigma * (cos2SigmaM + C * cosSigma * (-1.0 + 2.0 * cos2SigmaM * cos2SigmaM)));
        } while (Math.abs(lambda - lambdaPrev) > 1e-12 && ++iter < 200);

        boolean converged = iter < 200;
        double uSq = cosSqAlpha * (A * A - B * B) / (B * B);
        double bigA = 1.0 + uSq / 16384.0 * (4096.0 + uSq * (-768.0 + uSq * (320.0 - 175.0 * uSq)));
        double bigB = uSq / 1024.0 * (256.0 + uSq * (-128.0 + uSq * (74.0 - 47.0 * uSq)));
        double deltaSigma = bigB * sinSigma * (cos2SigmaM + bigB / 4.0
                * (cosSigma * (-1.0 + 2.0 * cos2SigmaM * cos2SigmaM)
                - bigB / 6.0 * cos2SigmaM * (-3.0 + 4.0 * sinSigma * sinSigma)
                * (-3.0 + 4.0 * cos2SigmaM * cos2SigmaM)));
        double s = B * bigA * (sigma - deltaSigma);

        double az1 = Math.toDegrees(Math.atan2(cosU2 * Math.sin(lambda),
                cosU1 * sinU2 - sinU1 * cosU2 * Math.cos(lambda)));
        double az2 = Math.toDegrees(Math.atan2(cosU1 * Math.sin(lambda),
                -sinU1 * cosU2 + cosU1 * sinU2 * Math.cos(lambda)));
        return new GeodesicResult(s, (az1 + 360.0) % 360.0, (az2 + 360.0) % 360.0, converged);
    }
}
