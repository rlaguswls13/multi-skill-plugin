package com.msp.http.webhooksig;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * Multi-provider HMAC-SHA256 webhook signature generator and constant-time verifier
 * supporting GitHub ({@code sha256=<hex>}), Stripe ({@code t=<ts>,v1=<hex>}), and
 * Slack ({@code v0=<hex>} over {@code v0:<ts>:<body>}).
 */
public final class WebhookSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final HexFormat HEX = HexFormat.of();
    public static final Duration DEFAULT_TOLERANCE = Duration.ofMinutes(5);

    private final Clock clock;

    public WebhookSignatureVerifier() {
        this(Clock.systemUTC());
    }

    public WebhookSignatureVerifier(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    // ==================== GitHub ====================

    /**
     * Generates a GitHub {@code X-Hub-Signature-256} header value ({@code sha256=<hex>}).
     */
    public String signGitHub(String secret, String payload) {
        requireSecret(secret);
        Objects.requireNonNull(payload, "payload");
        return "sha256=" + hmacSha256Hex(secret, payload.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Verifies a GitHub {@code X-Hub-Signature-256} header in constant time.
     */
    public WebhookVerificationResult verifyGitHub(String secret, String payload, String signatureHeader) {
        requireSecret(secret);
        Objects.requireNonNull(payload, "payload");
        if (signatureHeader == null || !signatureHeader.startsWith("sha256=")) {
            return WebhookVerificationResult.failure(WebhookProvider.GITHUB, "MALFORMED_HEADER", null);
        }
        String expected = signGitHub(secret, payload);
        boolean matches = constantTimeEquals(expected, signatureHeader.trim());
        return matches
                ? WebhookVerificationResult.ok(WebhookProvider.GITHUB, null)
                : WebhookVerificationResult.failure(WebhookProvider.GITHUB, "INVALID_SIGNATURE", null);
    }

    // ==================== Stripe ====================

    /**
     * Generates a Stripe {@code Stripe-Signature} header value ({@code t=<ts>,v1=<hex>}).
     */
    public String signStripe(String secret, long timestampEpochSeconds, String payload) {
        requireSecret(secret);
        Objects.requireNonNull(payload, "payload");
        String signedPayload = timestampEpochSeconds + "." + payload;
        String sig = hmacSha256Hex(secret, signedPayload.getBytes(StandardCharsets.UTF_8));
        return "t=" + timestampEpochSeconds + ",v1=" + sig;
    }

    /**
     * Verifies a Stripe {@code Stripe-Signature} header using default 5-minute replay tolerance.
     */
    public WebhookVerificationResult verifyStripe(String secret, String payload, String stripeSignatureHeader) {
        return verifyStripe(secret, payload, stripeSignatureHeader, DEFAULT_TOLERANCE);
    }

    /**
     * Verifies a Stripe {@code Stripe-Signature} header ({@code t=<ts>,v1=<hex>[,v1=<hex2>]})
     * with replay tolerance window and constant-time comparison.
     */
    public WebhookVerificationResult verifyStripe(
            String secret,
            String payload,
            String stripeSignatureHeader,
            Duration tolerance
    ) {
        requireSecret(secret);
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(tolerance, "tolerance");
        if (stripeSignatureHeader == null || stripeSignatureHeader.isBlank()) {
            return WebhookVerificationResult.failure(WebhookProvider.STRIPE, "MALFORMED_HEADER", null);
        }

        Long timestamp = null;
        List<String> v1Signatures = new ArrayList<>();
        for (String part : stripeSignatureHeader.split(",")) {
            String trimmed = part.trim();
            int eq = trimmed.indexOf('=');
            if (eq <= 0 || eq == trimmed.length() - 1) {
                continue;
            }
            String key = trimmed.substring(0, eq).trim();
            String value = trimmed.substring(eq + 1).trim();
            if ("t".equals(key)) {
                try {
                    timestamp = Long.parseLong(value);
                } catch (NumberFormatException e) {
                    return WebhookVerificationResult.failure(WebhookProvider.STRIPE, "INVALID_TIMESTAMP", null);
                }
            } else if ("v1".equals(key)) {
                v1Signatures.add(value);
            }
        }

        if (timestamp == null || v1Signatures.isEmpty()) {
            return WebhookVerificationResult.failure(WebhookProvider.STRIPE, "MALFORMED_HEADER", timestamp);
        }

        if (!isWithinTolerance(timestamp, tolerance)) {
            return WebhookVerificationResult.failure(WebhookProvider.STRIPE, "TIMESTAMP_OUT_OF_TOLERANCE", timestamp);
        }

        String signedPayload = timestamp + "." + payload;
        String expectedHex = hmacSha256Hex(secret, signedPayload.getBytes(StandardCharsets.UTF_8));
        for (String candidate : v1Signatures) {
            if (constantTimeEquals(expectedHex, candidate)) {
                return WebhookVerificationResult.ok(WebhookProvider.STRIPE, timestamp);
            }
        }
        return WebhookVerificationResult.failure(WebhookProvider.STRIPE, "INVALID_SIGNATURE", timestamp);
    }

    // ==================== Slack ====================

    /**
     * Generates a Slack {@code X-Slack-Signature} header value ({@code v0=<hex>})
     * over {@code v0:<timestamp>:<body>}.
     */
    public String signSlack(String secret, long timestampEpochSeconds, String payload) {
        requireSecret(secret);
        Objects.requireNonNull(payload, "payload");
        String baseString = "v0:" + timestampEpochSeconds + ":" + payload;
        return "v0=" + hmacSha256Hex(secret, baseString.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Verifies a Slack webhook using default 5-minute replay tolerance.
     */
    public WebhookVerificationResult verifySlack(
            String secret,
            String timestampHeader,
            String payload,
            String slackSignatureHeader
    ) {
        return verifySlack(secret, timestampHeader, payload, slackSignatureHeader, DEFAULT_TOLERANCE);
    }

    /**
     * Verifies a Slack {@code X-Slack-Signature} and {@code X-Slack-Request-Timestamp}
     * with replay tolerance window and constant-time comparison.
     */
    public WebhookVerificationResult verifySlack(
            String secret,
            String timestampHeader,
            String payload,
            String slackSignatureHeader,
            Duration tolerance
    ) {
        requireSecret(secret);
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(tolerance, "tolerance");
        if (timestampHeader == null || timestampHeader.isBlank()
                || slackSignatureHeader == null || !slackSignatureHeader.startsWith("v0=")) {
            return WebhookVerificationResult.failure(WebhookProvider.SLACK, "MALFORMED_HEADER", null);
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException e) {
            return WebhookVerificationResult.failure(WebhookProvider.SLACK, "INVALID_TIMESTAMP", null);
        }

        if (!isWithinTolerance(timestamp, tolerance)) {
            return WebhookVerificationResult.failure(WebhookProvider.SLACK, "TIMESTAMP_OUT_OF_TOLERANCE", timestamp);
        }

        String expected = signSlack(secret, timestamp, payload);
        boolean matches = constantTimeEquals(expected, slackSignatureHeader.trim());
        return matches
                ? WebhookVerificationResult.ok(WebhookProvider.SLACK, timestamp)
                : WebhookVerificationResult.failure(WebhookProvider.SLACK, "INVALID_SIGNATURE", timestamp);
    }

    private boolean isWithinTolerance(long timestampEpochSeconds, Duration tolerance) {
        long now = clock.instant().getEpochSecond();
        long diff = Math.abs(now - timestampEpochSeconds);
        return diff <= Math.max(0L, tolerance.toSeconds());
    }

    private static String hmacSha256Hex(String secret, byte[] data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return HEX.formatHex(mac.doFinal(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 computation failed", e);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static void requireSecret(String secret) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalArgumentException("Webhook signing secret must not be null or empty");
        }
    }
}
