package com.msp.time.budgetsplit;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineBudgetSplitterTest {

    @Test
    void splitsBudgetProportionallyAfterReserve() {
        var hops = List.of(
                new DeadlineBudgetSplitter.HopSpec("auth", 1.0, Duration.ofMillis(50), Duration.ofMillis(500)),
                new DeadlineBudgetSplitter.HopSpec("db", 3.0, Duration.ofMillis(50), Duration.ofMillis(1000))
        );
        var plan = DeadlineBudgetSplitter.split(Duration.ofMillis(1000), Duration.ofMillis(200), hops);
        assertEquals(Duration.ofMillis(200), plan.get("auth"));
        assertEquals(Duration.ofMillis(600), plan.get("db"));
    }

    @Test
    void clampsPerHopMaxAndNeverExceedsUsableBudget() {
        var hops = List.of(
                new DeadlineBudgetSplitter.HopSpec("fast", 5.0, Duration.ofMillis(10), Duration.ofMillis(100)),
                new DeadlineBudgetSplitter.HopSpec("slow", 5.0, Duration.ofMillis(10), Duration.ofMillis(500))
        );
        var plan = DeadlineBudgetSplitter.split(Duration.ofMillis(400), Duration.ofMillis(0), hops);
        assertEquals(Duration.ofMillis(100), plan.get("fast"));
        assertEquals(Duration.ofMillis(300), plan.get("slow"));
    }

    @Test
    void validatesHopSpecs() {
        assertThrows(IllegalArgumentException.class,
                () -> new DeadlineBudgetSplitter.HopSpec("x", 0.0, Duration.ZERO, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> DeadlineBudgetSplitter.split(Duration.ofSeconds(1), Duration.ZERO, List.of()));
    }
}
