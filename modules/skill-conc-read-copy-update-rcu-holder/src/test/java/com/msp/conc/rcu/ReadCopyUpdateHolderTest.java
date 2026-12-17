package com.msp.conc.rcu;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReadCopyUpdateHolderTest {

    @Test
    void readsWaitFreeAndUpdatesWithIncrementingEpoch() {
        var rcu = new ReadCopyUpdateHolder<>(List.of("a"));
        assertEquals(0L, rcu.readSnapshot().epoch());

        var s1 = rcu.update(old -> {
            List<String> copy = new ArrayList<>(old);
            copy.add("b");
            return List.copyOf(copy);
        });
        assertEquals(1L, s1.epoch());
        assertEquals(List.of("a", "b"), rcu.read());
    }

    @Test
    void supportsOptimisticCompareAndPublish() {
        var rcu = new ReadCopyUpdateHolder<>("v0");
        assertTrue(rcu.compareAndPublish(0L, "v1"));
        assertFalse(rcu.compareAndPublish(0L, "stale"));
        assertEquals("v1", rcu.read());
    }

    @Test
    void rejectsNullValues() {
        assertThrows(NullPointerException.class, () -> new ReadCopyUpdateHolder<>(null));
        var rcu = new ReadCopyUpdateHolder<>("x");
        assertThrows(NullPointerException.class, () -> rcu.update(v -> null));
    }
}
