package com.msp.http.varykey;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Parsed representation of one or more RFC 9110 §12.5.5 HTTP {@code Vary} response headers.
 *
 * @param wildcard    {@code true} when {@code *} appears anywhere in {@code Vary} (response is uncacheable)
 * @param headerNames canonically sorted, deduplicated, lowercased header names (empty if wildcard or no vary)
 */
public record VaryHeader(boolean wildcard, List<String> headerNames) {

    private static final Pattern HEADER_TOKEN_PATTERN = Pattern.compile("^[A-Za-z0-9!#$%&'*+\\-.^_`|~]+$");

    public static final VaryHeader WILDCARD = new VaryHeader(true, List.of());
    public static final VaryHeader NONE = new VaryHeader(false, List.of());

    public VaryHeader {
        Objects.requireNonNull(headerNames, "headerNames must not be null");
        if (wildcard) {
            headerNames = List.of();
        } else {
            Set<String> sorted = new TreeSet<>();
            for (String name : headerNames) {
                if (name == null || name.isBlank()) {
                    throw new IllegalArgumentException("Header name must not be blank");
                }
                String normalized = name.trim().toLowerCase(Locale.ROOT);
                if (!HEADER_TOKEN_PATTERN.matcher(normalized).matches() || "*".equals(normalized)) {
                    throw new IllegalArgumentException("Invalid HTTP header name in Vary: '" + name + "'");
                }
                sorted.add(normalized);
            }
            headerNames = List.copyOf(sorted);
        }
    }

    /**
     * Parses a single {@code Vary} header value (e.g. {@code "Accept-Encoding, Accept-Language"} or {@code "*"}).
     */
    public static VaryHeader parse(String varyHeaderValue) {
        if (varyHeaderValue == null || varyHeaderValue.isBlank()) {
            return NONE;
        }
        return parseAll(List.of(varyHeaderValue));
    }

    /**
     * Parses and merges multiple {@code Vary} header lines from an HTTP response.
     */
    public static VaryHeader parseAll(Collection<String> varyHeaderValues) {
        if (varyHeaderValues == null || varyHeaderValues.isEmpty()) {
            return NONE;
        }
        Set<String> names = new TreeSet<>();
        for (String header : varyHeaderValues) {
            if (header == null || header.isBlank()) {
                continue;
            }
            for (String token : header.split(",")) {
                String trimmed = token.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if ("*".equals(trimmed)) {
                    return WILDCARD;
                }
                if (!HEADER_TOKEN_PATTERN.matcher(trimmed).matches()) {
                    throw new IllegalArgumentException("Invalid header token in Vary: '" + trimmed + "'");
                }
                names.add(trimmed.toLowerCase(Locale.ROOT));
            }
        }
        return names.isEmpty() ? NONE : new VaryHeader(false, List.copyOf(names));
    }

    /**
     * Returns {@code true} if the response can be keyed and cached (i.e. {@code Vary} is not {@code *}).
     */
    public boolean isCacheable() {
        return !wildcard;
    }

    /**
     * Returns {@code true} if no request headers affect cache variance and it is not a wildcard.
     */
    public boolean isEmpty() {
        return !wildcard && headerNames.isEmpty();
    }

    /**
     * Formats back to a canonical HTTP {@code Vary} header value.
     */
    public String toHeaderValue() {
        if (wildcard) {
            return "*";
        }
        return String.join(", ", headerNames);
    }
}
