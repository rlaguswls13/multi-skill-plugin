package com.msp.http.traceparent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Immutable W3C Trace Context {@code tracestate} header model preserving vendor list-member order
 * (max 32 members, newest/updated entry promoted to front per W3C spec).
 */
public final class TraceState {

    public static final int MAX_MEMBERS = 32;

    // W3C Trace Context §3.3.1.1
    private static final Pattern SIMPLE_KEY = Pattern.compile("^[a-z][a-z0-9_\\-*/]{0,255}$");
    private static final Pattern MULTI_TENANT_KEY =
            Pattern.compile("^[a-z0-9][a-z0-9_\\-*/]{0,240}@[a-z][a-z0-9_\\-*/]{0,13}$");

    private final Map<String, String> entries;

    private TraceState(LinkedHashMap<String, String> ordered) {
        this.entries = Collections.unmodifiableMap(ordered);
    }

    public static TraceState empty() {
        return new TraceState(new LinkedHashMap<>());
    }

    /**
     * Parses a W3C {@code tracestate} header value.
     */
    public static TraceState parse(String header) {
        if (header == null || header.isBlank()) {
            return empty();
        }
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        String[] members = header.split(",");
        for (String raw : members) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int eq = trimmed.indexOf('=');
            if (eq <= 0 || eq == trimmed.length() - 1) {
                throw new IllegalArgumentException("Invalid tracestate list-member: " + trimmed);
            }
            String key = trimmed.substring(0, eq);
            String value = trimmed.substring(eq + 1);
            validateKey(key);
            validateValue(value);
            if (map.containsKey(key)) {
                throw new IllegalArgumentException("Duplicate tracestate key: " + key);
            }
            map.put(key, value);
            if (map.size() > MAX_MEMBERS) {
                throw new IllegalArgumentException("tracestate exceeds maximum of " + MAX_MEMBERS + " list-members");
            }
        }
        return new TraceState(map);
    }

    /**
     * Returns a new {@code TraceState} with {@code key=value} placed at the front (leftmost position)
     * per W3C Trace Context mutation rules, evicting the oldest rightmost entry if exceeding 32 members.
     */
    public TraceState put(String key, String value) {
        validateKey(key);
        validateValue(value);
        LinkedHashMap<String, String> next = new LinkedHashMap<>();
        next.put(key, value);
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            if (!entry.getKey().equals(key) && next.size() < MAX_MEMBERS) {
                next.put(entry.getKey(), entry.getValue());
            }
        }
        return new TraceState(next);
    }

    /**
     * Returns a new {@code TraceState} without the specified key.
     */
    public TraceState remove(String key) {
        Objects.requireNonNull(key, "key");
        if (!entries.containsKey(key)) {
            return this;
        }
        LinkedHashMap<String, String> next = new LinkedHashMap<>(entries);
        next.remove(key);
        return new TraceState(next);
    }

    public Optional<String> get(String key) {
        return Optional.ofNullable(entries.get(key));
    }

    public Map<String, String> entries() {
        return entries;
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }

    public String toHeaderValue() {
        if (entries.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>(entries.size());
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            parts.add(entry.getKey() + "=" + entry.getValue());
        }
        return String.join(",", parts);
    }

    private static void validateKey(String key) {
        if (key == null || (!SIMPLE_KEY.matcher(key).matches() && !MULTI_TENANT_KEY.matcher(key).matches())) {
            throw new IllegalArgumentException("Invalid tracestate key: " + key);
        }
    }

    private static void validateValue(String value) {
        if (value == null || value.isEmpty() || value.length() > 256) {
            throw new IllegalArgumentException("Invalid tracestate value length: " + value);
        }
        if (value.charAt(value.length() - 1) == ' ') {
            throw new IllegalArgumentException("tracestate value must not end with space: " + value);
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c > 0x7E || c == ',' || c == '=') {
                throw new IllegalArgumentException("Invalid character in tracestate value: " + value);
            }
        }
    }

    @Override
    public String toString() {
        return toHeaderValue();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TraceState that)) return false;
        return Objects.equals(entries, that.entries);
    }

    @Override
    public int hashCode() {
        return Objects.hash(entries);
    }
}
