package com.msp.ds.hamt;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PersistentHamtMapLiteTest {

    @Test
    void preservesPreviousVersionsOnPutAndRemove() {
        var v0 = PersistentHamtMapLite.<String, Integer>empty();
        var v1 = v0.put("a", 1).put("b", 2);
        var v2 = v1.put("a", 10).put("c", 3);
        var v3 = v2.remove("b");

        assertEquals(0, v0.size());
        assertEquals(Optional.of(1), v1.get("a"));
        assertEquals(Optional.of(10), v2.get("a"));
        assertEquals(Optional.of(2), v2.get("b"));
        assertEquals(Optional.empty(), v3.get("b"));
        assertEquals(2, v3.size());
    }

    @Test
    void handlesHashCollisionsGracefully() {
        record CollidingKey(String name) {
            @Override public int hashCode() { return 42; }
        }
        var m = PersistentHamtMapLite.<CollidingKey, String>empty()
                .put(new CollidingKey("k1"), "v1")
                .put(new CollidingKey("k2"), "v2");
        assertEquals(2, m.size());
        assertEquals(Optional.of("v1"), m.get(new CollidingKey("k1")));
        assertEquals(Optional.of("v2"), m.get(new CollidingKey("k2")));
        var m2 = m.remove(new CollidingKey("k1"));
        assertEquals(1, m2.size());
        assertEquals(Optional.of("v2"), m2.get(new CollidingKey("k2")));
    }

    @Test
    void storesAndRetrievesManyKeys() {
        var m = PersistentHamtMapLite.<Integer, Integer>empty();
        for (int i = 0; i < 200; i++) m = m.put(i, i * 10);
        assertEquals(200, m.size());
        assertEquals(Optional.of(1990), m.get(199));
    }
}
