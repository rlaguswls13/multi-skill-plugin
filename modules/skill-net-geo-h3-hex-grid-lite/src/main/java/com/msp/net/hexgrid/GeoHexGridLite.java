package com.msp.net.hexgrid;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java lightweight hexagonal spatial index (H3-inspired axial hex grid over Web Mercator projection).
 * Supports lat/lon to hex cell encoding, hex center decoding, 6-neighbor / k-ring enumeration, and axial hex distance.
 */
public final class GeoHexGridLite {

    public record HexCell(int resolution, int q, int r) {
        public String id() {
            return "h" + resolution + ":" + q + ":" + r;
        }
    }

    public record LatLon(double latitude, double longitude) {}

    private static final double SQRT3 = Math.sqrt(3.0);
    private static final int[][] DIRS = {
            {1, 0}, {1, -1}, {0, -1}, {-1, 0}, {-1, 1}, {0, 1}
    };

    private GeoHexGridLite() {
    }

    public static HexCell latLonToHex(double lat, double lon, int resolution) {
        validateLatLon(lat, lon);
        validateResolution(resolution);
        double scale = cellSizeDegrees(resolution);
        double x = lon / scale;
        double y = lat / scale;
        double qf = (2.0 / 3.0) * x;
        double rf = (-1.0 / 3.0) * x + (SQRT3 / 3.0) * y;
        return axialRound(resolution, qf, rf);
    }

    public static LatLon hexToCenter(HexCell cell) {
        double scale = cellSizeDegrees(cell.resolution());
        double x = (3.0 / 2.0) * cell.q();
        double y = (SQRT3 / 2.0) * cell.q() + SQRT3 * cell.r();
        return new LatLon(y * scale, x * scale);
    }

    public static int hexDistance(HexCell a, HexCell b) {
        if (a.resolution() != b.resolution()) {
            throw new IllegalArgumentException("Resolutions must match");
        }
        int dq = a.q() - b.q();
        int dr = a.r() - b.r();
        return (Math.abs(dq) + Math.abs(dq + dr) + Math.abs(dr)) / 2;
    }

    public static List<HexCell> kRing(HexCell center, int k) {
        if (k < 0) throw new IllegalArgumentException("k must be >= 0");
        List<HexCell> cells = new ArrayList<>();
        for (int dq = -k; dq <= k; dq++) {
            int rMin = Math.max(-k, -dq - k);
            int rMax = Math.min(k, -dq + k);
            for (int dr = rMin; dr <= rMax; dr++) {
                cells.add(new HexCell(center.resolution(), center.q() + dq, center.r() + dr));
            }
        }
        return List.copyOf(cells);
    }

    public static List<HexCell> neighbors(HexCell center) {
        List<HexCell> list = new ArrayList<>(6);
        for (int[] d : DIRS) {
            list.add(new HexCell(center.resolution(), center.q() + d[0], center.r() + d[1]));
        }
        return List.copyOf(list);
    }

    private static double cellSizeDegrees(int resolution) {
        return 10.0 / Math.pow(2.0, resolution);
    }

    private static HexCell axialRound(int resolution, double qf, double rf) {
        double sf = -qf - rf;
        int q = (int) Math.round(qf);
        int r = (int) Math.round(rf);
        int s = (int) Math.round(sf);
        double qDiff = Math.abs(q - qf);
        double rDiff = Math.abs(r - rf);
        double sDiff = Math.abs(s - sf);
        if (qDiff > rDiff && qDiff > sDiff) {
            q = -r - s;
        } else if (rDiff > sDiff) {
            r = -q - s;
        }
        return new HexCell(resolution, q, r);
    }

    private static void validateLatLon(double lat, double lon) {
        if (lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) {
            throw new IllegalArgumentException("Invalid lat/lon: " + lat + ", " + lon);
        }
    }

    private static void validateResolution(int resolution) {
        if (resolution < 0 || resolution > 15) {
            throw new IllegalArgumentException("resolution must be 0..15");
        }
    }
}
