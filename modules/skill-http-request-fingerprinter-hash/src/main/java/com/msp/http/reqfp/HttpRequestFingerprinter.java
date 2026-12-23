package com.msp.http.reqfp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Pure Java 21 deterministic HTTP request fingerprinter normalizing method, path, query, and selected headers.
 */
public final class HttpRequestFingerprinter {

    private HttpRequestFingerprinter() {
    }

    public static String canonicalize(
            String method,
            String path,
            Map<String, String> queryParams,
            Map<String, String> headers,
            Set<String> includedHeaders) {
        Objects.requireNonNull(method, "method must not be null");
        Objects.requireNonNull(path, "path must not be null");

        String normMethod = method.trim().toUpperCase(Locale.ROOT);
        String normPath = path.trim();
        if (normPath.length() > 1 && normPath.endsWith("/")) {
            normPath = normPath.substring(0, normPath.length() - 1);
        }

        TreeMap<String, String> sortedQuery = new TreeMap<>();
        if (queryParams != null) {
            sortedQuery.putAll(queryParams);
        }

        Set<String> allow = includedHeaders == null ? Set.of()
                : includedHeaders.stream().map(h -> h.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        TreeMap<String, String> sortedHeaders = new TreeMap<>();
        if (headers != null && !allow.isEmpty()) {
            headers.forEach((k, v) -> {
                String lk = k.toLowerCase(Locale.ROOT);
                if (allow.contains(lk)) {
                    sortedHeaders.put(lk, v == null ? "" : v.trim());
                }
            });
        }

        List<String> queryParts = sortedQuery.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue()).toList();
        List<String> headerParts = sortedHeaders.entrySet().stream()
                .map(e -> e.getKey() + ":" + e.getValue()).toList();
        return normMethod + "\n" + normPath + "\n" + String.join("&", queryParts) + "\n" + String.join("\n", headerParts);
    }

    public static String fingerprintSha256(
            String method,
            String path,
            Map<String, String> queryParams,
            Map<String, String> headers,
            Set<String> includedHeaders) {
        String canonical = canonicalize(method, path, queryParams, headers, includedHeaders);
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
