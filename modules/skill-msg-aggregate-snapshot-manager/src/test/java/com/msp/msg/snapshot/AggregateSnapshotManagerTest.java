package com.msp.msg.snapshot;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AggregateSnapshotManagerTest {

    record AccountState(String id, long balance) {}

    @Test
    void shouldSnapshotPolicyEvaluatesIntervalBoundaries() {
        assertFalse(AggregateSnapshotManager.shouldSnapshot(0, 0, 10));
        assertFalse(AggregateSnapshotManager.shouldSnapshot(9, 0, 10));
        assertTrue(AggregateSnapshotManager.shouldSnapshot(10, 0, 10));
        assertTrue(AggregateSnapshotManager.shouldSnapshot(25, 10, 10));
        assertFalse(AggregateSnapshotManager.shouldSnapshot(19, 10, 10));
        assertFalse(AggregateSnapshotManager.shouldSnapshot(10, 10, 1));
        assertFalse(AggregateSnapshotManager.shouldSnapshot(5, 10, 1));
    }

    @Test
    void saveAndLoadLatestReturnsHighestVersionWithClockTimestamp() {
        Instant now = Instant.parse("2026-07-02T08:30:00Z");
        AggregateSnapshotManager<AccountState> manager =
                new AggregateSnapshotManager<>(5, Clock.fixed(now, ZoneOffset.UTC));

        assertTrue(manager.loadLatest("acc-1").isEmpty());

        manager.save("acc-1", 10, new AccountState("acc-1", 1000));
        manager.save("acc-1", 20, new AccountState("acc-1", 2500));

        Optional<AggregateSnapshot<AccountState>> latest = manager.loadLatest("acc-1");
        assertTrue(latest.isPresent());
        assertEquals(20L, latest.get().version());
        assertEquals(2500L, latest.get().state().balance());
        assertEquals(now, latest.get().createdAt());
    }

    @Test
    void loadAtOrBeforeReturnsExactOrFloorVersion() {
        AggregateSnapshotManager<String> manager = new AggregateSnapshotManager<>();
        manager.save("ord-1", 5, "v5");
        manager.save("ord-1", 15, "v15");
        manager.save("ord-1", 30, "v30");

        assertTrue(manager.loadAtOrBefore("ord-1", 4).isEmpty());
        assertEquals("v5", manager.loadAtOrBefore("ord-1", 5).orElseThrow().state());
        assertEquals("v5", manager.loadAtOrBefore("ord-1", 14).orElseThrow().state());
        assertEquals("v15", manager.loadAtOrBefore("ord-1", 15).orElseThrow().state());
        assertEquals("v15", manager.loadAtOrBefore("ord-1", 29).orElseThrow().state());
        assertEquals("v30", manager.loadAtOrBefore("ord-1", 100).orElseThrow().state());
    }

    @Test
    void automaticRetentionKeepsOnlyLastNSnapshots() {
        AggregateSnapshotManager<String> manager = new AggregateSnapshotManager<>(2);
        manager.save("agg-1", 10, "s10");
        manager.save("agg-1", 20, "s20");
        manager.save("agg-1", 30, "s30");
        manager.save("agg-1", 15, "s15"); // older than 20 & 30, immediately pruned

        List<AggregateSnapshot<String>> retained = manager.listSnapshots("agg-1");
        assertEquals(2, retained.size());
        assertEquals(List.of(20L, 30L), retained.stream().map(AggregateSnapshot::version).toList());
    }

    @Test
    void manualRetainLastAndDeleteAllPruneCorrectly() {
        AggregateSnapshotManager<Integer> manager = new AggregateSnapshotManager<>();
        manager.save("agg-x", 1, 10);
        manager.save("agg-x", 2, 20);
        manager.save("agg-x", 3, 30);
        manager.save("agg-x", 4, 40);

        int evicted = manager.retainLast("agg-x", 2);
        assertEquals(2, evicted);
        assertEquals(List.of(3L, 4L), manager.listSnapshots("agg-x").stream().map(AggregateSnapshot::version).toList());
        assertEquals(0, manager.retainLast("agg-x", 5));

        manager.deleteAll("agg-x");
        assertEquals(0, manager.snapshotCount("agg-x"));
        assertTrue(manager.loadLatest("agg-x").isEmpty());
    }

    @Test
    void invalidInputsThrowExceptions() {
        AggregateSnapshotManager<String> manager = new AggregateSnapshotManager<>();

        assertThrows(IllegalArgumentException.class, () -> new AggregateSnapshotManager<>(0));
        assertThrows(NullPointerException.class, () -> new AggregateSnapshotManager<>(2, null));
        assertThrows(IllegalArgumentException.class, () -> AggregateSnapshotManager.shouldSnapshot(-1, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> AggregateSnapshotManager.shouldSnapshot(5, -1, 5));
        assertThrows(IllegalArgumentException.class, () -> AggregateSnapshotManager.shouldSnapshot(5, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> manager.save(" ", 1, "state"));
        assertThrows(IllegalArgumentException.class, () -> manager.save("a", 0, "state"));
        assertThrows(NullPointerException.class, () -> manager.save("a", 1, null));
        assertThrows(IllegalArgumentException.class, () -> manager.loadAtOrBefore("a", -1));
        assertThrows(IllegalArgumentException.class, () -> manager.retainLast("a", -1));
    }
}
