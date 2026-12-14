package com.msp.cache.timingwheel;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TimingWheelExpiringMapTest {

    @Test
    void expiresEntriesAcrossSingleAndMultiLapTicks() {
        var map = new TimingWheelExpiringMap<String, String>(4);
        map.put("short", "v1", 2);
        map.put("long", "v2", 6); // > wheelSize (multi-lap)

        assertEquals(Optional.of("v1"), map.get("short"));
        assertEquals(List.of("short"), map.advanceTicks(2));
        assertEquals(Optional.empty(), map.get("short"));
        assertEquals(Optional.of("v2"), map.get("long"));

        assertEquals(List.of("long"), map.advanceTicks(4));
        assertEquals(0, map.size());
    }

    @Test
    void supportsOverwriteAndExplicitRemove() {
        var map = new TimingWheelExpiringMap<String, Integer>(8);
        map.put("k", 1, 3);
        map.put("k", 2, 5);
        assertEquals(Optional.of(2), map.get("k"));
        assertTrue(map.remove("k"));
        assertEquals(0, map.size());
    }

    @Test
    void rejectsInvalidWheelSizeOrTtl() {
        assertThrows(IllegalArgumentException.class, () -> new TimingWheelExpiringMap<>(0));
        var map = new TimingWheelExpiringMap<String, String>(4);
        assertThrows(IllegalArgumentException.class, () -> map.put("a", "b", 0));
    }
}
