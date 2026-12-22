package com.msp.net.geojson;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Lightweight RFC 7946 GeoJSON serializer and point-feature parser for {@code Point},
 * {@code Feature}, and {@code FeatureCollection} payloads without external JSON libraries.
 */
public final class GeoJsonFeatureCodec {

    public record Position(double longitude, double latitude) {}

    public record Feature(String id, String geometryType, List<Position> coordinates, Map<String, Object> properties) {
        public Feature {
            Objects.requireNonNull(geometryType, "geometryType cannot be null");
            coordinates = List.copyOf(coordinates);
            properties = properties == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
        }

        public static Feature point(String id, double lon, double lat, Map<String, Object> props) {
            return new Feature(id, "Point", List.of(new Position(lon, lat)), props);
        }

        public static Feature lineString(String id, List<Position> coords, Map<String, Object> props) {
            return new Feature(id, "LineString", coords, props);
        }
    }

    private static final Pattern POINT_COORDS = Pattern.compile("\"coordinates\"\\s*:\\s*\\[\\s*(-?[0-9.]+)\\s*,\\s*(-?[0-9.]+)\\s*\\]");
    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    private GeoJsonFeatureCodec() {}

    public static String toGeoJson(Feature feature) {
        Objects.requireNonNull(feature, "feature cannot be null");
        StringBuilder sb = new StringBuilder("{\"type\":\"Feature\"");
        if (feature.id() != null) {
            sb.append(",\"id\":\"").append(escape(feature.id())).append('"');
        }
        sb.append(",\"geometry\":{\"type\":\"").append(escape(feature.geometryType())).append("\",\"coordinates\":");
        if ("Point".equals(feature.geometryType())) {
            Position p = feature.coordinates().get(0);
            sb.append('[').append(p.longitude()).append(',').append(p.latitude()).append(']');
        } else {
            sb.append('[');
            sb.append(feature.coordinates().stream()
                    .map(p -> "[" + p.longitude() + "," + p.latitude() + "]")
                    .collect(Collectors.joining(",")));
            sb.append(']');
        }
        sb.append("},\"properties\":{");
        sb.append(feature.properties().entrySet().stream()
                .map(e -> "\"" + escape(e.getKey()) + "\":" + formatJsonValue(e.getValue()))
                .collect(Collectors.joining(",")));
        sb.append("}}");
        return sb.toString();
    }

    public static String toFeatureCollection(List<Feature> features) {
        Objects.requireNonNull(features, "features cannot be null");
        return "{\"type\":\"FeatureCollection\",\"features\":["
                + features.stream().map(GeoJsonFeatureCodec::toGeoJson).collect(Collectors.joining(","))
                + "]}";
    }

    public static Feature parsePointFeature(String json) {
        Objects.requireNonNull(json, "json cannot be null");
        if (!json.contains("\"Point\"")) {
            throw new IllegalArgumentException("Expected GeoJSON Point feature");
        }
        Matcher m = POINT_COORDS.matcher(json);
        if (!m.find()) {
            throw new IllegalArgumentException("Missing Point coordinates");
        }
        double lon = Double.parseDouble(m.group(1));
        double lat = Double.parseDouble(m.group(2));
        Matcher idm = ID_PATTERN.matcher(json);
        String id = idm.find() ? idm.group(1) : null;
        return Feature.point(id, lon, lat, Map.of());
    }

    private static String formatJsonValue(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof Number || v instanceof Boolean) {
            return v.toString();
        }
        return "\"" + escape(v.toString()) + "\"";
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
