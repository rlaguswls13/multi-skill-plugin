package com.msp.fmt.geojsonwkt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 bidirectional GeoJSON <-> WKT converter for Point, LineString, and Polygon.
 */
public final class GeoJsonWktConverter {

    private static final Pattern TYPE_PATTERN = Pattern.compile("\"type\"\\s*:\\s*\"(Point|LineString|Polygon)\"");
    private static final Pattern PAIR_PATTERN = Pattern.compile("\\[\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)\\s*\\]");
    private static final Pattern RING_PATTERN = Pattern.compile("\\[\\s*(\\[\\s*-?\\d[\\s\\S]*?\\])\\s*\\]");

    private GeoJsonWktConverter() {
    }

    public static String geoJsonToWkt(String geoJson) {
        Objects.requireNonNull(geoJson, "geoJson must not be null");
        Matcher tm = TYPE_PATTERN.matcher(geoJson);
        if (!tm.find()) {
            throw new IllegalArgumentException("Unsupported or missing GeoJSON geometry type");
        }
        String type = tm.group(1);
        int coordIdx = geoJson.indexOf("\"coordinates\"");
        if (coordIdx < 0) {
            throw new IllegalArgumentException("Missing coordinates field");
        }
        String coordPart = geoJson.substring(coordIdx);
        return switch (type) {
            case "Point" -> {
                Matcher pm = PAIR_PATTERN.matcher(coordPart);
                if (!pm.find()) {
                    throw new IllegalArgumentException("Invalid Point coordinates");
                }
                yield "POINT (" + pm.group(1) + " " + pm.group(2) + ")";
            }
            case "LineString" -> "LINESTRING (" + formatPairs(extractPairs(coordPart)) + ")";
            case "Polygon" -> {
                List<String> rings = new ArrayList<>();
                Matcher rm = RING_PATTERN.matcher(coordPart);
                while (rm.find()) {
                    rings.add("(" + formatPairs(extractPairs(rm.group(1))) + ")");
                }
                if (rings.isEmpty()) {
                    throw new IllegalArgumentException("Invalid Polygon coordinates");
                }
                yield "POLYGON (" + String.join(", ", rings) + ")";
            }
            default -> throw new IllegalArgumentException("Unsupported type: " + type);
        };
    }

    public static String wktToGeoJson(String wkt) {
        Objects.requireNonNull(wkt, "wkt must not be null");
        String trimmed = wkt.trim();
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (upper.startsWith("POINT")) {
            String inner = extractInner(trimmed);
            String[] xy = inner.trim().split("\\s+");
            return "{\"type\":\"Point\",\"coordinates\":[" + xy[0] + "," + xy[1] + "]}";
        }
        if (upper.startsWith("LINESTRING")) {
            String inner = extractInner(trimmed);
            return "{\"type\":\"LineString\",\"coordinates\":[" + parseWktCoordList(inner) + "]}";
        }
        if (upper.startsWith("POLYGON")) {
            String inner = extractInner(trimmed);
            List<String> rings = new ArrayList<>();
            Matcher m = Pattern.compile("\\(([^()]+)\\)").matcher(inner);
            while (m.find()) {
                rings.add("[" + parseWktCoordList(m.group(1)) + "]");
            }
            return "{\"type\":\"Polygon\",\"coordinates\":[" + String.join(",", rings) + "]}";
        }
        throw new IllegalArgumentException("Unsupported WKT geometry: " + wkt);
    }

    private static List<String[]> extractPairs(String text) {
        List<String[]> pairs = new ArrayList<>();
        Matcher pm = PAIR_PATTERN.matcher(text);
        while (pm.find()) {
            pairs.add(new String[]{pm.group(1), pm.group(2)});
        }
        return pairs;
    }

    private static String formatPairs(List<String[]> pairs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pairs.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(pairs.get(i)[0]).append(' ').append(pairs.get(i)[1]);
        }
        return sb.toString();
    }

    private static String extractInner(String wkt) {
        int open = wkt.indexOf('(');
        int close = wkt.lastIndexOf(')');
        if (open < 0 || close <= open) {
            throw new IllegalArgumentException("Malformed WKT: " + wkt);
        }
        return wkt.substring(open + 1, close);
    }

    private static String parseWktCoordList(String list) {
        String[] pts = list.split(",");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pts.length; i++) {
            if (i > 0) sb.append(',');
            String[] xy = pts[i].trim().split("\\s+");
            sb.append('[').append(xy[0]).append(',').append(xy[1]).append(']');
        }
        return sb.toString();
    }
}
