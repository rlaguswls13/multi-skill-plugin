package com.msp.net.pluscode;

import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java Google Open Location Code (Plus Codes) 10-character encoder and decoder.
 */
public final class PlusCodeOlcCodec {

    private static final String ALPHABET = "23456789CFGHJMPQRVWX";
    private static final int BASE = 20;
    private static final double[] PAIR_RES = {20.0, 1.0, 0.05, 0.0025, 0.000125};

    public record CodeArea(double southLat, double westLon, double northLat, double eastLon) {
        public double centerLat() { return (southLat + northLat) / 2.0; }
        public double centerLon() { return (westLon + eastLon) / 2.0; }
    }

    private PlusCodeOlcCodec() {
    }

    public static String encode(double latitude, double longitude) {
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Coordinates out of WGS-84 bounds");
        }
        double lat = Math.min(latitude, 90.0 - 0.000125) + 90.0;
        double lon = (longitude == 180.0 ? -180.0 : longitude) + 180.0;

        StringBuilder sb = new StringBuilder(11);
        for (int i = 0; i < PAIR_RES.length; i++) {
            int latDigit = (int) Math.floor(lat / PAIR_RES[i]);
            int lonDigit = (int) Math.floor(lon / PAIR_RES[i]);
            latDigit = Math.max(0, Math.min(BASE - 1, latDigit));
            lonDigit = Math.max(0, Math.min(BASE - 1, lonDigit));
            lat -= latDigit * PAIR_RES[i];
            lon -= lonDigit * PAIR_RES[i];
            sb.append(ALPHABET.charAt(latDigit));
            sb.append(ALPHABET.charAt(lonDigit));
            if (i == 3) {
                sb.append('+');
            }
        }
        return sb.toString();
    }

    public static CodeArea decode(String plusCode) {
        Objects.requireNonNull(plusCode, "plusCode must not be null");
        String norm = plusCode.trim().toUpperCase(Locale.ROOT);
        int plus = norm.indexOf('+');
        if (plus != 8 || norm.length() < 10) {
            throw new IllegalArgumentException("Expected full 10-character Plus Code (XXXXXXXX+XX): " + plusCode);
        }
        String digits = norm.substring(0, 8) + norm.substring(9);
        if (digits.length() != 10) {
            throw new IllegalArgumentException("Unsupported Plus Code length: " + plusCode);
        }
        double lat = 0.0;
        double lon = 0.0;
        for (int i = 0; i < PAIR_RES.length; i++) {
            int latVal = ALPHABET.indexOf(digits.charAt(i * 2));
            int lonVal = ALPHABET.indexOf(digits.charAt(i * 2 + 1));
            if (latVal < 0 || lonVal < 0) {
                throw new IllegalArgumentException("Invalid Plus Code character in: " + plusCode);
            }
            lat += latVal * PAIR_RES[i];
            lon += lonVal * PAIR_RES[i];
        }
        double south = lat - 90.0;
        double west = lon - 180.0;
        double res = PAIR_RES[PAIR_RES.length - 1];
        return new CodeArea(south, west, south + res, west + res);
    }
}
