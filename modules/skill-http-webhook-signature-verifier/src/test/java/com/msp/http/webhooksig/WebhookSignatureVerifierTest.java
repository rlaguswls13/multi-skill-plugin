package com.msp.http.webhooksig;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class WebhookSignatureVerifierTest {

    private static final Instant FIXED_NOW = Instant.ofEpochSecond(1_700_000_000L);
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

    @Test
    void githubSignAndVerifySuccessAndTamperFailure() {
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(FIXED_CLOCK);
        String payload = "{\"action\":\"opened\",\"pull_request\":{\"id\":42}}";
        String sig = verifier.signGitHub("gh_secret_123", payload);

        assertTrue(sig.startsWith("sha256="));
        WebhookVerificationResult ok = verifier.verifyGitHub("gh_secret_123", payload, sig);
        assertTrue(ok.valid());
        assertEquals(WebhookProvider.GITHUB, ok.provider());

        WebhookVerificationResult tampered = verifier.verifyGitHub("gh_secret_123", payload + " ", sig);
        assertFalse(tampered.valid());
        assertEquals("INVALID_SIGNATURE", tampered.reason());
    }

    @Test
    void stripeSignAndVerifyWithKeyRotationMultipleV1() {
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(FIXED_CLOCK);
        long ts = FIXED_NOW.getEpochSecond() - 30;
        String payload = "{\"id\":\"evt_123\",\"type\":\"invoice.paid\"}";
        String validHeader = verifier.signStripe("whsec_live", ts, payload);

        // Simulate Stripe key rotation with an older v1 followed by the active v1
        String rotatedHeader = "t=" + ts + ",v1=deadbeef0000," + validHeader.substring(validHeader.indexOf("v1="));
        WebhookVerificationResult result = verifier.verifyStripe("whsec_live", payload, rotatedHeader);
        assertTrue(result.valid());
        assertEquals(ts, result.timestampEpochSeconds());
    }

    @Test
    void stripeReplayAttackRejectedOutsideTolerance() {
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(FIXED_CLOCK);
        long oldTs = FIXED_NOW.getEpochSecond() - 600; // 10 minutes ago
        String payload = "{\"id\":\"evt_old\"}";
        String header = verifier.signStripe("whsec_test", oldTs, payload);

        WebhookVerificationResult result = verifier.verifyStripe(
                "whsec_test", payload, header, Duration.ofMinutes(5));
        assertFalse(result.valid());
        assertEquals("TIMESTAMP_OUT_OF_TOLERANCE", result.reason());
    }

    @Test
    void slackSignAndVerifyValidAndExpiredTimestamp() {
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(FIXED_CLOCK);
        long ts = FIXED_NOW.getEpochSecond() - 10;
        String payload = "token=xyzz0WbapA4vBCDEFasx0q6G&command=%2Fdeploy";
        String sig = verifier.signSlack("slack_signing_secret", ts, payload);

        assertTrue(sig.startsWith("v0="));
        WebhookVerificationResult ok = verifier.verifySlack(
                "slack_signing_secret", String.valueOf(ts), payload, sig);
        assertTrue(ok.valid());
        assertEquals(WebhookProvider.SLACK, ok.provider());

        long expiredTs = FIXED_NOW.getEpochSecond() - 400;
        String expiredSig = verifier.signSlack("slack_signing_secret", expiredTs, payload);
        WebhookVerificationResult expired = verifier.verifySlack(
                "slack_signing_secret", String.valueOf(expiredTs), payload, expiredSig, Duration.ofMinutes(5));
        assertFalse(expired.valid());
        assertEquals("TIMESTAMP_OUT_OF_TOLERANCE", expired.reason());
    }

    @Test
    void malformedHeadersFailGracefully() {
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(FIXED_CLOCK);

        assertEquals("MALFORMED_HEADER", verifier.verifyGitHub("sec", "{}", "md5=1234").reason());
        assertEquals("MALFORMED_HEADER", verifier.verifyStripe("sec", "{}", "t=1700000000").reason());
        assertEquals("INVALID_TIMESTAMP", verifier.verifyStripe("sec", "{}", "t=notanumber,v1=abc").reason());
        assertEquals("INVALID_TIMESTAMP", verifier.verifySlack("sec", "abc", "{}", "v0=123").reason());
    }

    @Test
    void emptySecretThrowsIllegalArgumentException() {
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(FIXED_CLOCK);
        assertThrows(IllegalArgumentException.class, () -> verifier.signGitHub("", "{}"));
        assertThrows(IllegalArgumentException.class, () -> verifier.signStripe(null, 100L, "{}"));
        assertThrows(IllegalArgumentException.class, () -> verifier.signSlack("", 100L, "{}"));
    }
}
