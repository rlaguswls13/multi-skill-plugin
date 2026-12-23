package com.msp.crypto.jwkuri;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * RFC 9278 JWK Thumbprint URI (urn:ietf:params:oauth:jwk-thumbprint:sha-256:...) builder & parser.
 */
public final class JwkThumbprintUriBuilder {

    public static final String PREFIX = "urn:ietf:params:oauth:jwk-thumbprint:";

    public record ParsedUri(String hashAlgorithm, String thumbprintBase64Url) {
    }

    private JwkThumbprintUriBuilder() {
    }

    public static String canonicalJwkJson(Map<String, String> jwkMembers) {
        Objects.requireNonNull(jwkMembers, "jwkMembers must not be null");
        String kty = jwkMembers.get("kty");
        if (kty == null || kty.isBlank()) {
            throw new IllegalArgumentException("Missing required JWK member: kty");
        }
        List<String> requiredKeys = switch (kty) {
            case "RSA" -> List.of("e", "kty", "n");
            case "EC" -> List.of("crv", "kty", "x", "y");
            case "OKP" -> List.of("crv", "kty", "x");
            case "oct" -> List.of("k", "kty");
            default -> throw new IllegalArgumentException("Unsupported kty: " + kty);
        };
        Map<String, String> ordered = new LinkedHashMap<>();
        for (String key : requiredKeys) {
            String val = jwkMembers.get(key);
            if (val == null || val.isBlank()) {
                throw new IllegalArgumentException("Missing required JWK member for " + kty + ": " + key);
            }
            ordered.put(key, val);
        }
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (var e : ordered.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(e.getKey()).append("\":\"").append(escapeJson(e.getValue())).append('"');
        }
        return sb.append('}').toString();
    }

    public static String computeSha256Thumbprint(Map<String, String> jwkMembers) {
        String canonical = canonicalJwkJson(jwkMembers);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String buildSha256Uri(Map<String, String> jwkMembers) {
        return PREFIX + "sha-256:" + computeSha256Thumbprint(jwkMembers);
    }

    public static ParsedUri parseUri(String uri) {
        Objects.requireNonNull(uri, "uri must not be null");
        if (!uri.startsWith(PREFIX)) {
            throw new IllegalArgumentException("Not a JWK Thumbprint URI: " + uri);
        }
        String rest = uri.substring(PREFIX.length());
        int colon = rest.indexOf(':');
        if (colon <= 0 || colon == rest.length() - 1) {
            throw new IllegalArgumentException("Malformed JWK Thumbprint URI: " + uri);
        }
        return new ParsedUri(rest.substring(0, colon), rest.substring(colon + 1));
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
