package com.msp.crypto.kanonymity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;

/**
 * SHA-1 5-hex-char k-Anonymity breached password prefix/suffix matcher (HIBP Range API compatible).
 */
public final class PasswordBreachKAnonymity {

    public record KAnonymityQuery(String prefix5, String suffix35) {
    }

    public record BreachCheckResult(boolean breached, long count, String prefix5) {
    }

    private PasswordBreachKAnonymity() {
    }

    public static String sha1UpperHex(String password) {
        Objects.requireNonNull(password, "password must not be null");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 unavailable", e);
        }
    }

    public static KAnonymityQuery prepareQuery(String password) {
        String sha1 = sha1UpperHex(password);
        return new KAnonymityQuery(sha1.substring(0, 5), sha1.substring(5));
    }

    public static BreachCheckResult matchRangeResponse(String password, String hibpRangeResponseBody) {
        KAnonymityQuery query = prepareQuery(password);
        return matchRangeResponse(query, hibpRangeResponseBody);
    }

    public static BreachCheckResult matchRangeResponse(KAnonymityQuery query, String hibpRangeResponseBody) {
        Objects.requireNonNull(query, "query must not be null");
        if (hibpRangeResponseBody == null || hibpRangeResponseBody.isBlank()) {
            return new BreachCheckResult(false, 0L, query.prefix5());
        }
        String targetSuffix = query.suffix35().toUpperCase(Locale.ROOT);
        for (String line : hibpRangeResponseBody.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int colon = trimmed.indexOf(':');
            if (colon <= 0 || colon == trimmed.length() - 1) {
                continue;
            }
            String candidateSuffix = trimmed.substring(0, colon).trim().toUpperCase(Locale.ROOT);
            if (constantTimeEquals(candidateSuffix, targetSuffix)) {
                long count = Long.parseLong(trimmed.substring(colon + 1).trim());
                return new BreachCheckResult(count > 0, count, query.prefix5());
            }
        }
        return new BreachCheckResult(false, 0L, query.prefix5());
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}
