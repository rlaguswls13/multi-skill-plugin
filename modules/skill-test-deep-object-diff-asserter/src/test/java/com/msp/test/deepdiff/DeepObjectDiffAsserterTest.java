package com.msp.test.deepdiff;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DeepObjectDiffAsserterTest {

    @Test
    void reportsExactNestedPathDifferences() {
        var exp = Map.of("order", Map.of("items", List.of(Map.of("price", 100))));
        var act = Map.of("order", Map.of("items", List.of(Map.of("price", 120))));
        var diffs = DeepObjectDiffAsserter.diff(exp, act);
        assertEquals(1, diffs.size());
        assertEquals("$.order.items[0].price", diffs.get(0).path());
    }

    @Test
    void ignoresConfiguredVolatileKeys() {
        var exp = Map.of("id", 1, "timestamp", "t1");
        var act = Map.of("id", 1, "timestamp", "t2");
        assertDoesNotThrow(() -> DeepObjectDiffAsserter.assertDeepEquals(exp, act, Set.of("timestamp")));
    }

    @Test
    void throwsAssertionErrorOnMismatch() {
        assertThrows(AssertionError.class,
                () -> DeepObjectDiffAsserter.assertDeepEquals(List.of(1, 2), List.of(1, 3), Set.of()));
    }
}
