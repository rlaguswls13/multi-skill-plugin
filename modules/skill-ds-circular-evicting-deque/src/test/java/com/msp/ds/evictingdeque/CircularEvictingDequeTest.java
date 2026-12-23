package com.msp.ds.evictingdeque;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CircularEvictingDequeTest {

    @Test
    void overwritesOldestElementWhenCapacityExceeded() {
        var dq = new CircularEvictingDeque<String>(3);
        assertEquals(Optional.empty(), dq.offerLast("a"));
        assertEquals(Optional.empty(), dq.offerLast("b"));
        assertEquals(Optional.empty(), dq.offerLast("c"));
        assertEquals(Optional.of("a"), dq.offerLast("d"));

        assertEquals(1L, dq.evictedCount());
        assertEquals(List.of("b", "c", "d"), dq.toList());
        assertEquals(Optional.of("b"), dq.pollFirst());
        assertEquals(2, dq.size());
    }

    @Test
    void returnsEmptyWhenPollingEmptyDeque() {
        var dq = new CircularEvictingDeque<Integer>(2);
        assertEquals(Optional.empty(), dq.pollFirst());
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new CircularEvictingDeque<>(0));
    }
}
