package com.msp.crypto.signedurl;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Generates and verifies HMAC-SHA256 presigned URLs with expiration timestamp and optional IP restriction.
 */
public final class SignedUrlExpiryGenerator {

    private static final Base64.Encoder B64U = Base64.getUrlEncoder().withoutPadding();

    private final byte[] secretKey;
    private final Clock clock;

    public SignedUrlExpiryGenerator(byte[] secretKey, Clock clock) {
        Objects.requireNonNull(secretKey, "secretKey must not be null");
        if (secretKey.length < 16) {
            throw new IllegalArgumentException("secretKey must be at least 16 bytes");
        }
        this.secretKey = secretKey.clone();
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public String signUrl(String baseUrl, Duration ttl, String allowedClientIp) {
        Objects.requireNonNull(baseUrl, "baseUrl must not be null");
        Objects.requireNonNull(ttl, "ttl must not be null");
        long exp = clock.instant().plus(ttl).getEpochSecond();
        String ip = allowedClientIp == null ? "" : allowedClientIp.trim();
        String sig = computeSig(baseUrl, exp, ip);
        String sep = baseUrl.contains("?") ? "&" : "?";
        StringBuilder sb = new StringBuilder(baseUrl)
                .append(sep).append("exp=").append(exp);
        if (!ip.isEmpty()) {
            sb.append("&ip=").append(ip);
        }
        sb.append("&sig=").append(sig);
        return sb.toString();
    }

    public boolean verifyUrl(String signedUrl, String callerIp) {
        if (signedUrl == null || signedUrl.isBlank()) {
            return false;
        }
        int qIdx = signedUrl.indexOf('?');
        if (qIdx < 0) return false;

        String rawQuery = signedUrl.substring(qIdx + 1);
        Map<String, String> params = new LinkedHashMap<>();
        StringBuilder baseQuery = new StringBuilder();
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq < 0 ? pair : pair.substring(0, eq);
            String v = eq < 0 ? "" : pair.substring(eq + 1);
            if ("exp".equals(k) || "ip".equals(k) || "sig".equals(k)) {
                params.put(k, v);
            } else {
                if (!baseQuery.isEmpty()) baseQuery.append('&');
                baseQuery.append(pair);
            }
        }
        String expStr = params.get("exp");
        String sig = params.get("sig");
        String ip = params.getOrDefault("ip", "");
        if (expStr == null || sig == null) return false;
        long exp;
        try {
            exp = Long.parseLong(expStr);
        } catch (NumberFormatException e) {
            return false;
        }
        if (clock.instant().getEpochSecond() > exp) {
            return false;
        }
        if (!ip.isEmpty() && !ip.equals(callerIp)) {
            return false;
        }
        String base = signedUrl.substring(0, qIdx) + (baseQuery.isEmpty() ? "" : "?" + baseQuery);
        String expected = computeSig(base, exp, ip);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                sig.getBytes(StandardCharsets.US_ASCII));
    }

    private String computeSig(String baseUrl, long exp, String ip) {
        URI.create(baseUrl); // syntax check
        String canonical = baseUrl + "|" + exp + "|" + ip;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey, "HmacSHA256"));
            return B64U.encodeToString(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }
}
