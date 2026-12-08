package com.msp.http.webhooksig;

/**
 * Outcome of a webhook HMAC-SHA256 signature and replay-window verification.
 */
public record WebhookVerificationResult(
        boolean valid,
        WebhookProvider provider,
        String reason,
        Long timestampEpochSeconds
) {
    public static WebhookVerificationResult ok(WebhookProvider provider, Long timestampEpochSeconds) {
        return new WebhookVerificationResult(true, provider, "OK", timestampEpochSeconds);
    }

    public static WebhookVerificationResult failure(
            WebhookProvider provider,
            String reason,
            Long timestampEpochSeconds
    ) {
        return new WebhookVerificationResult(false, provider, reason, timestampEpochSeconds);
    }
}
