package com.msp.net.maidenhead;

import java.util.Objects;

/**
 * Pure Java Maidenhead (QTH) grid locator encoder and decoder supporting 4, 6, and 8 character precision.
 */
public final class MaidenheadGridCodec {

    public record LatLon(double latitude, double longitude) {}

    private MaidenheadGridCodec() {
    }

    public static String encode(double latitude, double longitude, int precisionChars) {
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Coordinates out of WGS-84 range");
        }
        if (precisionChars != 4 && precisionChars != 6 && precisionChars != 8) {
            throw new IllegalArgumentException("precisionChars must be 4, 6, or 8");
        }
        double adjLon = longitude + 180.0;
        double adjLat = latitude + 90.0;

        int fieldLon = Math.min(17, (int) (adjLon / 20.0));
        int fieldLat = Math.min(17, (int) (adjLat / 10.0));
        adjLon -= fieldLon * 20.0;
        adjLat -= fieldLat * 10.0;

        int sqLon = Math.min(9, (int) (adjLon / 2.0));
        int sqLat = Math.min(9, (int) (adjLat / 1.0));
        adjLon -= sqLon * 2.0;
        adjLat -= sqLat * 1.0;

        StringBuilder sb = new StringBuilder(precisionChars);
        sb.append((char) ('A' + fieldLon)).append((char) ('A' + fieldLat));
        sb.append((char) ('0' + sqLon)).append((char) ('0' + sqLat));

        if (precisionChars >= 6) {
            int subLon = Math.min(23, (int) (adjLon * 12.0));
            int subLat = Math.min(23, (int) (adjLat * 24.0));
            adjLon -= subLon / 12.0;
            adjLat -= subLat / 24.0;
            sb.append((char) ('a' + subLon)).append((char) ('a' + subLat));
        }
        if (precisionChars == 8) {
            int extLon = Math.min(9, (int) (adjLon * 120.0));
            int extLat = Math.min(9, (int) (adjLat * 240.0));
            sb.append((char) ('0' + extLon)).append((char) ('0' + extLat));
        }
        return sb.toString();
    }

    public static LatLon decodeCenter(String locator) {
        Objects.requireNonNull(locator, "locator must not be null");
        String s = locator.trim();
        int len = s.length();
        if (len != 4 && len != 6 && len != 8) {
            throw new IllegalArgumentException("Locator length must be 4, 6, or 8: " + locator);
        }
        int fLon = Character.toUpperCase(s.charAt(0)) - 'A';
        int fLat = Character.toUpperCase(s.charAt(1)) - 'A';
        int sLon = s.charAt(2) - '0';
        int sLat = s.charAt(3) - '0';
        if (fLon < 0 || fLon > 17 || fLat < 0 || fLat > 17 || sLon < 0 || sLon > 9 || sLat < 0 || sLat > 9) {
            throw new IllegalArgumentException("Invalid Maidenhead locator: " + locator);
        }
        double lon = fLon * 20.0 + sLon * 2.0 - 180.0;
        double lat = fLat * 10.0 + sLat * 1.0 - 90.0;
        double lonStep = 2.0;
        double latStep = 1.0;

        if (len >= 6) {
            int subLon = Character.toLowerCase(s.charAt(4)) - 'a';
            int subLat = Character.toLowerCase(s.charAt(5)) - 'a';
            if (subLon < 0 || subLon > 23 || subLat < 0 || subLat > 23) {
                throw new IllegalArgumentException("Invalid subsquare in locator: " + locator);
            }
            lon += subLon / 12.0;
            lat += subLat / 24.0;
            lonStep = 1.0 / 12.0;
            latStep = 1.0 / 24.0;
        }
        if (len == 8) {
            int extLon = s.charAt(6) - '0';
            int extLat = s.charAt(7) - '0';
            if (extLon < 0 || extLon > 9 || extLat < 0 || extLat > 9) {
                throw new IllegalArgumentException("Invalid extended square in locator: " + locator);
            }
            lon += extLon / 120.0;
            lat += extLat / 240.0;
            lonStep = 1.0 / 120.0;
            latStep = 1.0 / 240.0;
        }
        return new LatLon(lat + latStep / 2.0, lon + lonStep / 2.0);
    }
}
