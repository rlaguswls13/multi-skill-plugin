package com.msp.conc.pullstream;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReactivePullStreamLiteTest {

    @Test
    void deliversStrictlyAccordingToRequestedDemand() {
        var stream = ReactivePullStreamLite.fromIterable(List.of(1, 2, 3, 4, 5));
        assertEquals(List.of(1, 2), stream.request(2));
        assertFalse(stream.isExhausted());
        assertEquals(List.of(3, 4), stream.request(2));
        assertEquals(List.of(5), stream.request(5));
        assertTrue(stream.isExhausted());
    }

    @Test
    void composesFilterAndMapOperatorsLazily() {
        var stream = ReactivePullStreamLite.fromIterable(List.of(1, 2, 3, 4, 5, 6))
                .filter(x -> x % 2 == 0)
                .map(x -> x * 10);
        assertEquals(List.of(20, 40), stream.request(2));
        assertEquals(List.of(60), stream.request(2));
    }

    @Test
    void rejectsNonPositiveDemand() {
        var stream = ReactivePullStreamLite.fromIterable(List.of(1));
        assertThrows(IllegalArgumentException.class, () -> stream.request(0));
    }
}
