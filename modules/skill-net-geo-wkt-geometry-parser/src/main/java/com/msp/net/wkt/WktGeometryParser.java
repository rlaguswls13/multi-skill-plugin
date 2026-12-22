package com.msp.net.wkt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * OGC Well-Known Text (WKT) parser and serializer for {@code POINT}, {@code LINESTRING},
 * and {@code POLYGON} (with optional interior hole rings).
 */
public final class WktGeometryParser {

    public record Coord(double x, double y) {
        public String toWkt() {
            return formatNum(x) + " " + formatNum(y);
        }
    }

    public sealed interface Geometry permits Point, LineString, Polygon {
        String toWkt();
    }

    public record Point(Coord coord) implements Geometry {
        @Override
        public String toWkt() {
            return "POINT (" + coord.toWkt() + ")";
        }
    }

    public record LineString(List<Coord> coords) implements Geometry {
        public LineString {
            coords = List.copyOf(coords);
            if (coords.size() < 2) {
                throw new IllegalArgumentException("LINESTRING requires at least 2 coordinates");
            }
        }

        @Override
        public String toWkt() {
            return "LINESTRING (" + coords.stream().map(Coord::toWkt).collect(Collectors.joining(", ")) + ")";
        }
    }

    public record Polygon(List<List<Coord>> rings) implements Geometry {
        public Polygon {
            rings = rings.stream().map(List::copyOf).toList();
            if (rings.isEmpty() || rings.get(0).size() < 4) {
                throw new IllegalArgumentException("POLYGON exterior ring requires at least 4 coordinates");
            }
        }

        @Override
        public String toWkt() {
            String body = rings.stream()
                    .map(r -> "(" + r.stream().map(Coord::toWkt).collect(Collectors.joining(", ")) + ")")
                    .collect(Collectors.joining(", "));
            return "POLYGON (" + body + ")";
        }
    }

    private WktGeometryParser() {}

    public static Geometry parse(String wkt) {
        Objects.requireNonNull(wkt, "wkt cannot be null");
        String trimmed = wkt.trim();
        int open = trimmed.indexOf('(');
        int close = trimmed.lastIndexOf(')');
        if (open <= 0 || close != trimmed.length() - 1) {
            throw new IllegalArgumentException("Malformed WKT: " + wkt);
        }
        String type = trimmed.substring(0, open).trim().toUpperCase(Locale.ROOT);
        String inner = trimmed.substring(open + 1, close).trim();
        return switch (type) {
            case "POINT" -> new Point(parseCoord(inner));
            case "LINESTRING" -> new LineString(parseCoordList(inner));
            case "POLYGON" -> new Polygon(parseRings(inner));
            default -> throw new IllegalArgumentException("Unsupported WKT geometry type: " + type);
        };
    }

    private static Coord parseCoord(String s) {
        String[] parts = s.trim().split("\\s+");
        if (parts.length < 2) {
            throw new IllegalArgumentException("Invalid coordinate: " + s);
        }
        return new Coord(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]));
    }

    private static List<Coord> parseCoordList(String s) {
        List<Coord> out = new ArrayList<>();
        for (String item : s.split(",")) {
            out.add(parseCoord(item));
        }
        return out;
    }

    private static List<List<Coord>> parseRings(String s) {
        List<List<Coord>> rings = new ArrayList<>();
        int depth = 0;
        int start = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                if (depth == 0) {
                    start = i + 1;
                }
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0 && start >= 0) {
                    rings.add(parseCoordList(s.substring(start, i)));
                    start = -1;
                }
            }
        }
        if (rings.isEmpty()) {
            throw new IllegalArgumentException("No rings found in POLYGON");
        }
        return rings;
    }

    private static String formatNum(double v) {
        if (v == (long) v) {
            return Long.toString((long) v);
        }
        return Double.toString(v);
    }
}
