package com.msp.msg.claimcheck;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ClaimCheckPayloadStoreTest {

    private static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant start) { this.now = start; }
        void advance(Duration d) { this.now = this.now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void checksInAndClaimsPayloadWithSha256Integrity() {
        var store = new ClaimCheckPayloadStore(Duration.ofMinutes(5));
        var ticket = store.checkInUtf8("{\"invoice\":\"large-payload-12345\"}");
        assertTrue(ticket.claimId().startsWith("chk-"));
        assertEquals(64, ticket.sha256Hex().length());
        assertTrue(store.verifyIntegrity(ticket));
        assertEquals(Optional.of("{\"invoice\":\"large-payload-12345\"}"), store.claimUtf8(ticket.claimId()));
    }

    @Test
    void claimAndDeleteRemovesPayloadAfterConsumption() {
        var store = new ClaimCheckPayloadStore(Duration.ofMinutes(5));
        var ticket = store.checkIn(new byte[]{1, 2, 3, 4});
        assertArrayEquals(new byte[]{1, 2, 3, 4}, store.claimAndDelete(ticket.claimId()).orElseThrow());
        assertTrue(store.claim(ticket.claimId()).isEmpty());
    }

    @Test
    void expiresPayloadsPastTtl() {
        var clock = new MutableClock(Instant.parse("2026-06-01T00:00:00Z"));
        var store = new ClaimCheckPayloadStore(Duration.ofSeconds(30), clock);
        var ticket = store.checkInUtf8("temp-blob");
        clock.advance(Duration.ofSeconds(31));
        assertTrue(store.claim(ticket.claimId()).isEmpty());
        assertEquals(0, store.size());
    }

    @Test
    void purgesExpiredEntriesAndRetainsActiveOnes() {
        var clock = new MutableClock(Instant.parse("2026-06-01T00:00:00Z"));
        var store = new ClaimCheckPayloadStore(Duration.ofSeconds(10), clock);
        store.checkInUtf8("old");
        clock.advance(Duration.ofSeconds(6));
        var active = store.checkInUtf8("new");
        clock.advance(Duration.ofSeconds(5));
        assertEquals(1, store.purgeExpired());
        assertEquals(1, store.size());
        assertTrue(store.claim(active.claimId()).isPresent());
    }
}
