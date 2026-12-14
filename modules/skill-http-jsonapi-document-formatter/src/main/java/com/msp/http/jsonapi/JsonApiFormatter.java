package com.msp.http.jsonapi;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * JSON:API 1.1 (application/vnd.api+json) document formatter (Pure Java 21).
 */
public final class JsonApiFormatter {

    public record ResourceIdentifier(String type, String id) {
        public ResourceIdentifier {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(id, "id");
        }
    }

    public record ResourceObject(String type, String id, Map<String, Object> attributes,
                                 Map<String, ResourceIdentifier> relationships) {
        public ResourceObject {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(id, "id");
            attributes = attributes == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
            relationships = relationships == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(relationships));
        }

        public static ResourceObject of(String type, String id, Map<String, Object> attributes) {
            return new ResourceObject(type, id, attributes, Map.of());
        }
    }

    public record ErrorObject(String status, String code, String title, String detail) {
    }

    private JsonApiFormatter() {
    }

    public static String formatSingle(ResourceObject resource, Map<String, Object> meta) {
        Objects.requireNonNull(resource, "resource");
        StringBuilder sb = new StringBuilder("{\"jsonapi\":{\"version\":\"1.1\"},\"data\":");
        sb.append(encodeResource(resource));
        appendMeta(sb, meta);
        return sb.append("}").toString();
    }

    public static String formatCollection(List<ResourceObject> resources, Map<String, Object> meta) {
        Objects.requireNonNull(resources, "resources");
        StringBuilder sb = new StringBuilder("{\"jsonapi\":{\"version\":\"1.1\"},\"data\":[");
        for (int i = 0; i < resources.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(encodeResource(resources.get(i)));
        }
        sb.append("]");
        appendMeta(sb, meta);
        return sb.append("}").toString();
    }

    public static String formatErrors(List<ErrorObject> errors) {
        Objects.requireNonNull(errors, "errors");
        if (errors.isEmpty()) throw new IllegalArgumentException("errors must not be empty");
        StringBuilder sb = new StringBuilder("{\"jsonapi\":{\"version\":\"1.1\"},\"errors\":[");
        for (int i = 0; i < errors.size(); i++) {
            if (i > 0) sb.append(",");
            ErrorObject err = errors.get(i);
            sb.append("{");
            boolean first = true;
            if (err.status() != null) { sb.append("\"status\":").append(quote(err.status())); first = false; }
            if (err.code() != null) { if (!first) sb.append(","); sb.append("\"code\":").append(quote(err.code())); first = false; }
            if (err.title() != null) { if (!first) sb.append(","); sb.append("\"title\":").append(quote(err.title())); first = false; }
            if (err.detail() != null) { if (!first) sb.append(","); sb.append("\"detail\":").append(quote(err.detail())); }
            sb.append("}");
        }
        return sb.append("]}").toString();
    }

    private static String encodeResource(ResourceObject r) {
        StringBuilder sb = new StringBuilder("{\"type\":");
        sb.append(quote(r.type())).append(",\"id\":").append(quote(r.id()));
        if (!r.attributes().isEmpty()) {
            sb.append(",\"attributes\":").append(encodeMap(r.attributes()));
        }
        if (!r.relationships().isEmpty()) {
            sb.append(",\"relationships\":{");
            int idx = 0;
            for (Map.Entry<String, ResourceIdentifier> e : r.relationships().entrySet()) {
                if (idx++ > 0) sb.append(",");
                sb.append(quote(e.getKey())).append(":{\"data\":{\"type\":")
                        .append(quote(e.getValue().type())).append(",\"id\":")
                        .append(quote(e.getValue().id())).append("}}");
            }
            sb.append("}");
        }
        return sb.append("}").toString();
    }

    private static void appendMeta(StringBuilder sb, Map<String, Object> meta) {
        if (meta != null && !meta.isEmpty()) {
            sb.append(",\"meta\":").append(encodeMap(meta));
        }
    }

    private static String encodeMap(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("{");
        int idx = 0;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (idx++ > 0) sb.append(",");
            sb.append(quote(e.getKey())).append(":").append(encodeVal(e.getValue()));
        }
        return sb.append("}").toString();
    }

    private static String encodeVal(Object v) {
        if (v == null) return "null";
        if (v instanceof Number || v instanceof Boolean) return v.toString();
        return quote(v.toString());
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
