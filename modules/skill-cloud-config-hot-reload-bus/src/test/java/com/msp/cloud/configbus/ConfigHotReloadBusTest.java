package com.msp.cloud.configbus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConfigHotReloadBusTest {

    @Test
    void computesAddedModifiedAndRemovedKeysAccurately() {
        ConfigHotReloadBus bus = new ConfigHotReloadBus(Map.of(
                "db.host", "db-1.internal",
                "db.pool", "10",
                "legacy.flag", "true"
        ));
        assertEquals(1L, bus.currentVersion());

        ConfigDiff diff = bus.publish(Map.of(
                "db.host", "db-1.internal",
                "db.pool", "32",
                "cache.ttl", "60s"
        ));

        assertEquals(2L, diff.version());
        assertEquals(2L, bus.currentVersion());
        assertEquals(1, diff.added().size());
        assertEquals("60s", diff.added().get("cache.ttl").newValue());
        assertEquals(1, diff.modified().size());
        assertEquals("10", diff.modified().get("db.pool").oldValue());
        assertEquals("32", diff.modified().get("db.pool").newValue());
        assertEquals(1, diff.removed().size());
        assertEquals("true", diff.removed().get("legacy.flag").oldValue());
        assertEquals("32", bus.get("db.pool").orElseThrow());
        assertTrue(bus.get("legacy.flag").isEmpty());
    }

    @Test
    void identicalSnapshotIsNoOpWithoutNotifyingSubscribers() {
        ConfigHotReloadBus bus = new ConfigHotReloadBus(Map.of("app.mode", "prod"));
        List<ConfigDiff> received = new ArrayList<>();
        bus.subscribe((diff, snap) -> received.add(diff));

        ConfigDiff diff = bus.publish(Map.of("app.mode", "prod"));
        assertTrue(diff.isEmpty());
        assertEquals(1L, bus.currentVersion());
        assertTrue(received.isEmpty());
    }

    @Test
    void prefixSubscribersOnlyReceiveMatchingChanges() {
        ConfigHotReloadBus bus = new ConfigHotReloadBus();
        List<ConfigDiff> dbDiffs = new ArrayList<>();
        List<ConfigDiff> cacheDiffs = new ArrayList<>();

        bus.subscribePrefix("db.", (diff, snap) -> dbDiffs.add(diff));
        bus.subscribePrefix("cache.", (diff, snap) -> cacheDiffs.add(diff));

        bus.publish(Map.of("db.pool", "16", "app.name", "orders"));
        assertEquals(1, dbDiffs.size());
        assertEquals(Map.of("db.pool", new ConfigChange("db.pool", ConfigChangeType.ADDED, null, "16")),
                dbDiffs.get(0).changes());
        assertTrue(cacheDiffs.isEmpty());

        bus.publish(Map.of("db.pool", "16", "app.name", "orders", "cache.size", "1000"));
        assertEquals(1, dbDiffs.size());
        assertEquals(1, cacheDiffs.size());
        assertTrue(cacheDiffs.get(0).changes().containsKey("cache.size"));
    }

    @Test
    void globalSubscriberUnsubscribeAndExceptionIsolation() throws Exception {
        ConfigHotReloadBus bus = new ConfigHotReloadBus();
        List<Long> versions = new ArrayList<>();

        bus.subscribe((diff, snap) -> {
            throw new RuntimeException("boom");
        });
        AutoCloseable handle = bus.subscribe((diff, snap) -> versions.add(diff.version()));

        bus.publish(Map.of("k1", "v1"));
        assertEquals(List.of(1L), versions);

        handle.close();
        bus.publish(Map.of("k1", "v2"));
        assertEquals(List.of(1L), versions);
    }

    @Test
    void snapshotIsolationPreventsExternalMutation() {
        Map<String, String> mutable = new HashMap<>();
        mutable.put("http.port", "8080");

        ConfigHotReloadBus bus = new ConfigHotReloadBus(mutable);
        mutable.put("http.port", "9999");

        assertEquals("8080", bus.get("http.port").orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> bus.currentSnapshot().put("x", "y"));
    }

    @Test
    void rejectsNullOrBlankKeysAndNullValues() {
        ConfigHotReloadBus bus = new ConfigHotReloadBus();
        assertThrows(NullPointerException.class, () -> bus.publish(null));

        Map<String, String> blankKey = new HashMap<>();
        blankKey.put("  ", "val");
        assertThrows(IllegalArgumentException.class, () -> bus.publish(blankKey));

        Map<String, String> nullVal = new HashMap<>();
        nullVal.put("valid.key", null);
        assertThrows(IllegalArgumentException.class, () -> bus.publish(nullVal));
    }
}
