package com.msp.http.idempotency;

import com.msp.http.idempotency.IdempotencyDecision.Action;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyKeyManagerTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant start) {
            this.current = start;
        }

        void advance(Duration d) {
            this.current = this.current.plus(d);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void acquireCompleteAndReplayCachedResponse() {
        IdempotencyKeyManager manager = new IdempotencyKeyManager(Duration.ofMinutes(10));
        String fp = IdempotencyKeyManager.computeFingerprint("POST", "/v1/payments", "{\"amount\":5000}");

        IdempotencyDecision first = manager.acquire("idem-001", fp);
        assertEquals(Action.PROCEED, first.action());

        CachedHttpResponse response = new CachedHttpResponse(
                201, Map.of("X-Order-Id", "ord_123"), "{\"status\":\"PAID\"}");
        manager.complete("idem-001", response);

        IdempotencyDecision second = manager.acquire("idem-001", fp);
        assertEquals(Action.REPLAY, second.action());
        assertEquals(201, second.suggestedHttpStatus());
        assertEquals("{\"status\":\"PAID\"}", second.cachedResponse().body());
        assertEquals("ord_123", second.cachedResponse().headers().get("X-Order-Id"));
    }

    @Test
    void concurrentInProgressRequestReturns409Conflict() {
        IdempotencyKeyManager manager = new IdempotencyKeyManager(Duration.ofMinutes(5));
        String fp = IdempotencyKeyManager.computeFingerprint("POST", "/v1/orders", "{\"sku\":\"A1\"}");

        assertEquals(Action.PROCEED, manager.acquire("idem-concurrent", fp).action());

        IdempotencyDecision duplicate = manager.acquire("idem-concurrent", fp);
        assertEquals(Action.CONFLICT_IN_PROGRESS, duplicate.action());
        assertEquals(409, duplicate.suggestedHttpStatus());
    }

    @Test
    void payloadFingerprintMismatchReturns422Unprocessable() {
        IdempotencyKeyManager manager = new IdempotencyKeyManager(Duration.ofMinutes(5));
        String fp1 = IdempotencyKeyManager.computeFingerprint("POST", "/v1/payments", "{\"amount\":1000}");
        String fp2 = IdempotencyKeyManager.computeFingerprint("POST", "/v1/payments", "{\"amount\":9999}");

        assertEquals(Action.PROCEED, manager.acquire("idem-fp", fp1).action());
        IdempotencyDecision mismatchWhileInProgress = manager.acquire("idem-fp", fp2);
        assertEquals(Action.UNPROCESSABLE_FINGERPRINT_MISMATCH, mismatchWhileInProgress.action());
        assertEquals(422, mismatchWhileInProgress.suggestedHttpStatus());

        manager.complete("idem-fp", CachedHttpResponse.of(200, "ok"));
        IdempotencyDecision mismatchAfterComplete = manager.acquire("idem-fp", fp2);
        assertEquals(Action.UNPROCESSABLE_FINGERPRINT_MISMATCH, mismatchAfterComplete.action());
        assertEquals(422, mismatchAfterComplete.suggestedHttpStatus());
    }

    @Test
    void ttlExpirationAllowsReAcquisitionAndPurgeRemovesExpired() {
        MutableClock clock = new MutableClock(Instant.parse("2026-06-01T00:00:00Z"));
        IdempotencyKeyManager manager = new IdempotencyKeyManager(Duration.ofSeconds(60), clock);
        String fp = IdempotencyKeyManager.computeFingerprint("POST", "/v1/jobs", "{}");

        assertEquals(Action.PROCEED, manager.acquire("idem-ttl", fp).action());
        manager.complete("idem-ttl", CachedHttpResponse.of(200, "done"));
        assertTrue(manager.inspect("idem-ttl").isPresent());

        clock.advance(Duration.ofSeconds(61));
        assertTrue(manager.inspect("idem-ttl").isEmpty());
        assertEquals(1, manager.purgeExpired());

        assertEquals(Action.PROCEED, manager.acquire("idem-ttl", fp).action());
    }

    @Test
    void markFailedAllowsSafeRetry() {
        IdempotencyKeyManager manager = new IdempotencyKeyManager(Duration.ofMinutes(5));
        String fp = IdempotencyKeyManager.computeFingerprint("POST", "/v1/transfers", "{\"to\":\"acc2\"}");

        assertEquals(Action.PROCEED, manager.acquire("idem-retry", fp).action());
        manager.markFailed("idem-retry");

        IdempotencyDecision retry = manager.acquire("idem-retry", fp);
        assertEquals(Action.PROCEED, retry.action());
    }

    @Test
    void invalidArgumentsThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> new IdempotencyKeyManager(Duration.ZERO));
        IdempotencyKeyManager manager = new IdempotencyKeyManager(Duration.ofMinutes(1));
        assertThrows(IllegalArgumentException.class, () -> manager.acquire("  ", "fp"));
        assertThrows(IllegalArgumentException.class, () -> manager.acquire("key", ""));
        assertThrows(IllegalStateException.class, () ->
                manager.complete("missing-key", CachedHttpResponse.of(200, "ok")));
    }
}
