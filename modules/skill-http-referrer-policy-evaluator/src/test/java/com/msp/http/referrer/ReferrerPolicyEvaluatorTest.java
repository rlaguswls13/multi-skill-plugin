package com.msp.http.referrer;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ReferrerPolicyEvaluatorTest {

    @Test
    void strictOriginWhenCrossOriginHandlesSameCrossAndDowngrade() {
        String src = "https://user:pass@app.example.com/orders/42?tab=items#top";
        assertEquals(Optional.of("https://app.example.com/orders/42?tab=items"),
                ReferrerPolicyEvaluator.evaluate(
                        ReferrerPolicyEvaluator.Policy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN,
                        src, "https://app.example.com/checkout"));

        assertEquals(Optional.of("https://app.example.com/"),
                ReferrerPolicyEvaluator.evaluate(
                        ReferrerPolicyEvaluator.Policy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN,
                        src, "https://cdn.other.com/img.png"));

        assertEquals(Optional.empty(),
                ReferrerPolicyEvaluator.evaluate(
                        ReferrerPolicyEvaluator.Policy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN,
                        src, "http://insecure.other.com/page"));
    }

    @Test
    void noReferrerAndSameOriginAndUnsafeUrl() {
        String src = "https://a.com/secret?k=1";
        assertEquals(Optional.empty(), ReferrerPolicyEvaluator.evaluate(
                ReferrerPolicyEvaluator.Policy.NO_REFERRER, src, "https://a.com/b"));
        assertEquals(Optional.empty(), ReferrerPolicyEvaluator.evaluate(
                ReferrerPolicyEvaluator.Policy.SAME_ORIGIN, src, "https://b.com/c"));
        assertEquals(Optional.of("https://a.com/secret?k=1"), ReferrerPolicyEvaluator.evaluate(
                ReferrerPolicyEvaluator.Policy.UNSAFE_URL, src, "http://b.com/c"));
    }

    @Test
    void parsesPolicyHeaderAndRejectsUnknown() {
        assertEquals(ReferrerPolicyEvaluator.Policy.STRICT_ORIGIN,
                ReferrerPolicyEvaluator.Policy.parse("  strict-origin "));
        assertThrows(IllegalArgumentException.class,
                () -> ReferrerPolicyEvaluator.Policy.parse("invalid-policy"));
    }
}
