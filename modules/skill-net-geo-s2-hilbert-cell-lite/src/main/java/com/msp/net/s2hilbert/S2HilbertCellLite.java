package com.msp.net.s2hilbert;

import java.util.ArrayList;
import java.util.List;

/**
 * Hilbert-curve 2D spatial cell indexer projecting WGS-84 (lat, lon) coordinates onto a
 * hierarchical {@code 2^level x 2^level} grid for locality-preserving spatial range queries.
 */
public final class S2HilbertCellLite {

    public record LatLon(double latitude, double longitude) {}

    public record CellId(int level, long index) {
        public CellId {
            if (level < 1 || level > 20) {
                throw new IllegalArgumentException("level must be between 1 and 20");
            }
            if (index < 0 || index >= (1L << (2 * level))) {
                throw new IllegalArgumentException("index out of range for level " + level);
            }
        }

        public String toHex() {
            return String.format("L%02d:%010x", level, index);
        }
    }

    private S2HilbertCellLite() {}

    public static CellId encode(double lat, double lon, int level) {
        validateLatLon(lat, lon);
        if (level < 1 || level > 20) {
            throw new IllegalArgumentException("level must be between 1 and 20");
        }
        int n = 1 << level;
        int x = Math.min(n - 1, Math.max(0, (int) Math.floor(((lon + 180.0) / 360.0) * n)));
        int y = Math.min(n - 1, Math.max(0, (int) Math.floor(((lat + 90.0) / 180.0) * n)));
        return new CellId(level, xyToHilbert(n, x, y));
    }

    public static LatLon decodeCenter(CellId cell) {
        int n = 1 << cell.level();
        int[] xy = hilbertToXy(n, cell.index());
        double lon = ((xy[0] + 0.5) / n) * 360.0 - 180.0;
        double lat = ((xy[1] + 0.5) / n) * 180.0 - 90.0;
        return new LatLon(lat, lon);
    }

    public static CellId parent(CellId cell) {
        if (cell.level() <= 1) {
            throw new IllegalArgumentException("Level 1 cell has no parent");
        }
        return new CellId(cell.level() - 1, cell.index() >>> 2);
    }

    public static List<CellId> neighbors(CellId cell) {
        int n = 1 << cell.level();
        int[] xy = hilbertToXy(n, cell.index());
        List<CellId> out = new ArrayList<>(8);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                int nx = Math.floorMod(xy[0] + dx, n);
                int ny = xy[1] + dy;
                if (ny >= 0 && ny < n) {
                    out.add(new CellId(cell.level(), xyToHilbert(n, nx, ny)));
                }
            }
        }
        return List.copyOf(out);
    }

    public static long xyToHilbert(int n, int x, int y) {
        long d = 0;
        int cx = x;
        int cy = y;
        for (int s = n >>> 1; s > 0; s >>>= 1) {
            int rx = (cx & s) > 0 ? 1 : 0;
            int ry = (cy & s) > 0 ? 1 : 0;
            d += (long) s * s * ((3 * rx) ^ ry);
            int[] rot = rotate(s, cx, cy, rx, ry);
            cx = rot[0];
            cy = rot[1];
        }
        return d;
    }

    public static int[] hilbertToXy(int n, long d) {
        int x = 0;
        int y = 0;
        long t = d;
        for (int s = 1; s < n; s <<= 1) {
            int rx = (int) (1 & (t >>> 1));
            int ry = (int) (1 & (t ^ rx));
            int[] rot = rotate(s, x, y, rx, ry);
            x = rot[0] + s * rx;
            y = rot[1] + s * ry;
            t >>>= 2;
        }
        return new int[]{x, y};
    }

    private static int[] rotate(int n, int x, int y, int rx, int ry) {
        if (ry == 0) {
            if (rx == 1) {
                x = n - 1 - x;
                y = n - 1 - y;
            }
            int tmp = x;
            x = y;
            y = tmp;
        }
        return new int[]{x, y};
    }

    private static void validateLatLon(double lat, double lon) {
        if (lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) {
            throw new IllegalArgumentException("Invalid coordinates: (" + lat + ", " + lon + ")");
        }
    }
}
