package com.msp.sys.dotenv;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable representation of a parsed {@code .env} file preserving insertion order.
 */
public final class DotenvDocument {

    private final Map<String, String> entries;

    public DotenvDocument(Map<String, String> entries) {
        Objects.requireNonNull(entries, "entries must not be null");
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
    }

    /**
     * Returns the value for {@code key}, or {@code null} if not present.
     */
    public String get(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return entries.get(key);
    }

    /**
     * Returns an {@link Optional} containing the value for {@code key}.
     */
    public Optional<String> find(String key) {
        return Optional.ofNullable(get(key));
    }

    /**
     * Returns the value for {@code key}, or {@code defaultValue} if missing.
     */
    public String getOrDefault(String key, String defaultValue) {
        Objects.requireNonNull(key, "key must not be null");
        return entries.getOrDefault(key, defaultValue);
    }

    /**
     * Parses the value for {@code key} as an {@code int}, or returns {@code defaultValue} if missing.
     *
     * @throws NumberFormatException if the key exists and is not a valid integer
     */
    public int getInt(String key, int defaultValue) {
        String val = get(key);
        return val == null ? defaultValue : Integer.parseInt(val.trim());
    }

    /**
     * Parses the value for {@code key} as a {@code boolean} ({@code true/1/yes/on} vs {@code false/0/no/off}),
     * or returns {@code defaultValue} if missing.
     */
    public boolean getBoolean(String key, boolean defaultValue) {
        String val = get(key);
        if (val == null) {
            return defaultValue;
        }
        return switch (val.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "true", "1", "yes", "on" -> true;
            case "false", "0", "no", "off" -> false;
            default -> throw new IllegalArgumentException("Invalid boolean value for key '" + key + "': " + val);
        };
    }

    public boolean containsKey(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return entries.containsKey(key);
    }

    /**
     * Returns an unmodifiable ordered map view of all parsed entries.
     */
    public Map<String, String> asMap() {
        return entries;
    }

    public int size() {
        return entries.size();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }
}
