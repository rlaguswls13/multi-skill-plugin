package com.msp.fin.giftcard;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

/**
 * Pure Java 21 human-friendly gift card and voucher code generator with Luhn-mod-N check character.
 */
public final class GiftCardVoucherGenerator {

    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"; // 32 unambiguous chars
    private static final int RADIX = ALPHABET.length();

    private GiftCardVoucherGenerator() {
    }

    public static String generate(String prefix, int bodyLength) {
        return generate(prefix, bodyLength, new SecureRandom());
    }

    public static String generate(String prefix, int bodyLength, Random random) {
        Objects.requireNonNull(random, "random must not be null");
        if (bodyLength < 4) {
            throw new IllegalArgumentException("bodyLength must be >= 4");
        }
        StringBuilder body = new StringBuilder(bodyLength);
        for (int i = 0; i < bodyLength - 1; i++) {
            body.append(ALPHABET.charAt(random.nextInt(RADIX)));
        }
        body.append(computeCheckChar(body.toString()));
        String grouped = groupBy4(body.toString());
        return (prefix == null || prefix.isBlank()) ? grouped : prefix.toUpperCase(Locale.ROOT) + "-" + grouped;
    }

    public static char computeCheckChar(String payload) {
        Objects.requireNonNull(payload, "payload must not be null");
        int factor = 2;
        int sum = 0;
        for (int i = payload.length() - 1; i >= 0; i--) {
            int codePoint = ALPHABET.indexOf(payload.charAt(i));
            if (codePoint < 0) {
                throw new IllegalArgumentException("Invalid character in voucher payload: " + payload.charAt(i));
            }
            int addend = factor * codePoint;
            factor = (factor == 2) ? 1 : 2;
            addend = (addend / RADIX) + (addend % RADIX);
            sum += addend;
        }
        int checkCodePoint = (RADIX - (sum % RADIX)) % RADIX;
        return ALPHABET.charAt(checkCodePoint);
    }

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        String stripped = code.trim().toUpperCase(Locale.ROOT);
        // Strip leading non-alphabet prefix if separated by '-'
        int firstDash = stripped.indexOf('-');
        String candidate = stripped.replace("-", "");
        if (firstDash > 0) {
            String maybePrefix = stripped.substring(0, firstDash);
            boolean prefixHasInvalid = maybePrefix.chars().anyMatch(c -> ALPHABET.indexOf(c) < 0);
            if (prefixHasInvalid) {
                candidate = stripped.substring(firstDash + 1).replace("-", "");
            } else {
                // Verify both whole and prefix-stripped safely via known suffix check
                String after = stripped.substring(firstDash + 1).replace("-", "");
                if (after.length() >= 4 && checkRaw(after)) {
                    return true;
                }
            }
        }
        return candidate.length() >= 4 && checkRaw(candidate);
    }

    private static boolean checkRaw(String raw) {
        for (int i = 0; i < raw.length(); i++) {
            if (ALPHABET.indexOf(raw.charAt(i)) < 0) return false;
        }
        String body = raw.substring(0, raw.length() - 1);
        return computeCheckChar(body) == raw.charAt(raw.length() - 1);
    }

    private static String groupBy4(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && i % 4 == 0) sb.append('-');
            sb.append(s.charAt(i));
        }
        return sb.toString();
    }
}
