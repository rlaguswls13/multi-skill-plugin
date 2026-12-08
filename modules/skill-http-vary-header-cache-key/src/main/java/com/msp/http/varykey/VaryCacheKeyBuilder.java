package com.msp.http.varykey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 9110 §4.1 / §12.5.5 HTTP {@code Vary}-aware canonical cache key builder.
 * Normalizes method, URI, and selected request header values (case-insensitive lookup, whitespace collapsing,
 * RFC 9110 comma-joining of multi-valued headers, distinct absent sentinel) and hashes via SHA-256.
 */
public final class VaryCacheKeyBuilder {

    private static final Pattern HORIZONTAL_WS = Pattern.compile("[ \\t]+");
    private static final String ABSENT_SENTINEL = "<absent>";

    private VaryCacheKeyBuilder() {
    }

    /**
     * Builds a canonical cache key from multi-valued request headers and a parsed {@link VaryHeader}.
     */
    public static CacheKeyResult build(
            String method,
            String normalizedUri,
            VaryHeader vary,
            Map<String, List<String>> requestHeaders
    ) {
        Objects.requireNonNull(method, "method must not be null");
        Objects.requireNonNull(normalizedUri, "normalizedUri must not be null");
        Objects.requireNonNull(vary, "vary must not be null");

        String normMethod = method.trim().toUpperCase(Locale.ROOT);
        String normUri = normalizedUri.trim();
        if (normMethod.isEmpty()) {
            throw new IllegalArgumentException("HTTP method must not be blank");
        }
        if (normUri.isEmpty()) {
            throw new IllegalArgumentException("URI must not be blank");
        }

        if (!vary.isCacheable()) {
            return CacheKeyResult.uncacheable(vary);
        }

        // Case-insensitive lookup map consolidating duplicate header casings
        Map<String, List<String>> lowerHeaders = new LinkedHashMap<>();
        if (requestHeaders != null) {
            for (Map.Entry<String, List<String>> entry : requestHeaders.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                String lowerKey = entry.getKey().trim().toLowerCase(Locale.ROOT);
                List<String> values = entry.getValue();
                if (values != null) {
                    lowerHeaders.computeIfAbsent(lowerKey, k -> new ArrayList<>()).addAll(values);
                }
            }
        }

        StringBuilder canonical = new StringBuilder();
        canonical.append(normMethod).append('\n').append(normUri);

        for (String varyName : vary.headerNames()) {
            canonical.append('\n').append(varyName).append('=');
            List<String> rawValues = lowerHeaders.get(varyName);
            if (rawValues == null) {
                canonical.append(ABSENT_SENTINEL);
            } else {
                canonical.append(normalizeHeaderValues(rawValues));
            }
        }

        String canonicalStr = canonical.toString();
        String hash = sha256Hex(canonicalStr);
        return new CacheKeyResult(true, canonicalStr, hash, vary);
    }

    /**
     * Convenience overload accepting a raw {@code Vary} header string and single-valued header map.
     */
    public static CacheKeyResult buildFromSingleValues(
            String method,
            String normalizedUri,
            String varyHeader,
            Map<String, String> requestHeaders
    ) {
        VaryHeader vary = VaryHeader.parse(varyHeader);
        Map<String, List<String>> multi = new LinkedHashMap<>();
        if (requestHeaders != null) {
            for (Map.Entry<String, String> entry : requestHeaders.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    multi.put(entry.getKey(), List.of(entry.getValue()));
                }
            }
        }
        return build(method, normalizedUri, vary, multi);
    }

    private static String normalizeHeaderValues(List<String> rawValues) {
        List<String> normalized = new ArrayList<>(rawValues.size());
        for (String val : rawValues) {
            if (val == null) {
                continue;
            }
            String collapsed = HORIZONTAL_WS.matcher(val.trim()).replaceAll(" ");
            normalized.add(collapsed);
        }
        return String.join(", ", normalized);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 MessageDigest unavailable", e);
        }
    }
}
