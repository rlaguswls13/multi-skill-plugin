package com.msp.cloud.checkpoint;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class BatchJobCheckpointStoreTest {

    @Test
    void savesAndLoadsResumableCheckpoint() {
        var store = new BatchJobCheckpointStore(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
        store.save("etl-users", 10_000L, "cursor-abc");
        var cp = store.load("etl-users").orElseThrow();
        assertEquals(10_000L, cp.offset());
        assertEquals("cursor-abc", cp.cursorToken());
    }

    @Test
    void enforcesMonotonicAdvanceOnly() {
        var store = new BatchJobCheckpointStore(Clock.systemUTC());
        assertTrue(store.advanceIfGreater("job1", 100L, "c1"));
        assertFalse(store.advanceIfGreater("job1", 90L, "stale"));
        assertFalse(store.advanceIfGreater("job1", 100L, "dup"));
        assertTrue(store.advanceIfGreater("job1", 200L, "c2"));
        assertEquals(200L, store.load("job1").orElseThrow().offset());
    }

    @Test
    void resetsCheckpointCleanly() {
        var store = new BatchJobCheckpointStore(Clock.systemUTC());
        store.save("job1", 50L, null);
        store.reset("job1");
        assertTrue(store.load("job1").isEmpty());
    }
}
