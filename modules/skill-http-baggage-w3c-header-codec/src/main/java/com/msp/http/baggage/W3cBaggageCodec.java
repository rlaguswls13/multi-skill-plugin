package com.msp.http.baggage;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * W3C Baggage HTTP header parser and serializer supporting percent-encoded values
 * and optional semicolon-delimited member properties.
 */
public final class W3cBaggageCodec {

    public record BaggageEntry(String value, Map<String, String> properties) {
        public BaggageEntry {
            Objects.requireNonNull(value, "value cannot be null");
            properties = properties == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
        }

        public static BaggageEntry of(String value) {
            return new BaggageEntry(value, Map.of());
        }
    }

    private W3cBaggageCodec() {}

    public static Map<String, BaggageEntry> parse(String header) {
        if (header == null || header.isBlank()) {
            return Map.of();
        }
        Map<String, BaggageEntry> result = new LinkedHashMap<>();
        String[] members = header.split(",");
        for (String rawMember : members) {
            String member = rawMember.trim();
            if (member.isEmpty()) {
                continue;
            }
            String[] segments = member.split(";");
            int eq = segments[0].indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = segments[0].substring(0, eq).trim();
            String val = decode(segments[0].substring(eq + 1).trim());
            Map<String, String> props = new LinkedHashMap<>();
            for (int i = 1; i < segments.length; i++) {
                String seg = segments[i].trim();
                if (seg.isEmpty()) {
                    continue;
                }
                int peq = seg.indexOf('=');
                if (peq > 0) {
                    props.put(seg.substring(0, peq).trim(), seg.substring(peq + 1).trim());
                } else {
                    props.put(seg, "");
                }
            }
            result.put(key, new BaggageEntry(val, props));
        }
        return Collections.unmodifiableMap(result);
    }

    public static String serialize(Map<String, BaggageEntry> entries) {
        Objects.requireNonNull(entries, "entries cannot be null");
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, BaggageEntry> e : entries.entrySet()) {
            if (!sb.isEmpty()) {
                sb.append(',');
            }
            sb.append(e.getKey()).append('=').append(encode(e.getValue().value()));
            for (Map.Entry<String, String> prop : e.getValue().properties().entrySet()) {
                sb.append(';').append(prop.getKey());
                if (!prop.getValue().isEmpty()) {
                    sb.append('=').append(prop.getValue());
                }
            }
        }
        return sb.toString();
    }

    private static String encode(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String decode(String v) {
        return URLDecoder.decode(v, StandardCharsets.UTF_8);
    }
}
