package com.msp.crypto.hmacreq;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Canonical HTTP request HMAC-SHA256 signer and constant-time verifier with timestamp skew guard (Pure Java 21).
 */
public final class HmacRequestSigner {

    public record RequestSpec(String method, String path, Map<String, String> queryParams,
                              byte[] body, Instant timestamp) {
        public RequestSpec {
            Objects.requireNonNull(method, "method");
            Objects.requireNonNull(path, "path");
            method = method.toUpperCase(Locale.ROOT);
            queryParams = queryParams == null ? Map.of() : new TreeMap<>(queryParams);
            body = body == null ? new byte[0] : body.clone();
            Objects.requireNonNull(timestamp, "timestamp");
        }
    }

    private final byte[] secretKey;

    public HmacRequestSigner(byte[] secretKey) {
        Objects.requireNonNull(secretKey, "secretKey");
        if (secretKey.length == 0) throw new IllegalArgumentException("secretKey must not be empty");
        this.secretKey = secretKey.clone();
    }

    public HmacRequestSigner(String secretKey) {
        this(Objects.requireNonNull(secretKey, "secretKey").getBytes(StandardCharsets.UTF_8));
    }

    public String canonicalString(RequestSpec req) {
        Objects.requireNonNull(req, "req");
        String canonicalQuery = req.queryParams().entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));
        String bodyHash = sha256Hex(req.body());
        return req.method() + "\n"
                + req.path() + "\n"
                + canonicalQuery + "\n"
                + req.timestamp().getEpochSecond() + "\n"
                + bodyHash;
    }

    public String sign(RequestSpec req) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey, "HmacSHA256"));
            byte[] raw = mac.doFinal(canonicalString(req).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC signing failed", e);
        }
    }

    public boolean verify(RequestSpec req, String signatureHex, Instant now, Duration maxSkew) {
        Objects.requireNonNull(req, "req");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(maxSkew, "maxSkew");
        if (signatureHex == null || signatureHex.isBlank()) {
            return false;
        }
        Duration diff = Duration.between(req.timestamp(), now).abs();
        if (diff.compareTo(maxSkew) > 0) {
            return false;
        }
        String expected = sign(req);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                signatureHex.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    private static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
