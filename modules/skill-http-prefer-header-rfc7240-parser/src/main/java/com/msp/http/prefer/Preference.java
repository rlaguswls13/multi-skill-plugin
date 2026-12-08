package com.msp.http.prefer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Represents a single RFC 7240 preference element ({@code token [ "=" word ] *( ";" parameter )}).
 *
 * @param name       normalized lowercase preference name (e.g. {@code respond-async}, {@code return}, {@code wait})
 * @param value      optional preference value (nullable for flag preferences like {@code respond-async})
 * @param parameters immutable map of lowercase parameter names to optional values (empty string if parameter has no value)
 */
public record Preference(String name, String value, Map<String, String> parameters) {

    static final Pattern TOKEN_PATTERN = Pattern.compile("^[A-Za-z0-9!#$%&'*+\\-.^_`|~]+$");

    public Preference {
        Objects.requireNonNull(name, "name must not be null");
        String normName = name.trim().toLowerCase(Locale.ROOT);
        if (normName.isEmpty() || !TOKEN_PATTERN.matcher(normName).matches()) {
            throw new IllegalArgumentException("Invalid RFC 7240 preference token: '" + name + "'");
        }
        name = normName;

        Map<String, String> normParams = new LinkedHashMap<>();
        if (parameters != null) {
            for (Map.Entry<String, String> e : parameters.entrySet()) {
                if (e.getKey() == null) {
                    throw new IllegalArgumentException("Parameter name must not be null");
                }
                String pName = e.getKey().trim().toLowerCase(Locale.ROOT);
                if (pName.isEmpty() || !TOKEN_PATTERN.matcher(pName).matches()) {
                    throw new IllegalArgumentException("Invalid RFC 7240 parameter token: '" + e.getKey() + "'");
                }
                normParams.put(pName, e.getValue() == null ? "" : e.getValue());
            }
        }
        parameters = Collections.unmodifiableMap(normParams);
    }

    public static Preference of(String name) {
        return new Preference(name, null, Map.of());
    }

    public static Preference of(String name, String value) {
        return new Preference(name, value, Map.of());
    }

    public static Preference of(String name, String value, Map<String, String> parameters) {
        return new Preference(name, value, parameters);
    }

    public boolean hasValue() {
        return value != null;
    }

    public Optional<String> parameter(String paramName) {
        if (paramName == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(parameters.get(paramName.trim().toLowerCase(Locale.ROOT)));
    }

    /**
     * Formats this preference including parameters for a {@code Prefer} request header.
     */
    public String toHeaderToken() {
        return format(true);
    }

    /**
     * Formats this preference without parameters for a {@code Preference-Applied} response header (RFC 7240 §3).
     */
    public String toAppliedToken() {
        return format(false);
    }

    private String format(boolean includeParameters) {
        StringBuilder sb = new StringBuilder(name);
        if (value != null) {
            sb.append('=').append(formatWord(value));
        }
        if (includeParameters) {
            for (Map.Entry<String, String> entry : parameters.entrySet()) {
                sb.append("; ").append(entry.getKey());
                if (!entry.getValue().isEmpty()) {
                    sb.append('=').append(formatWord(entry.getValue()));
                }
            }
        }
        return sb.toString();
    }

    private static String formatWord(String raw) {
        if (!raw.isEmpty() && TOKEN_PATTERN.matcher(raw).matches()) {
            return raw;
        }
        return "\"" + raw.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
