package com.msp.conc.drr;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DeficitRoundRobinSchedulerTest {

    @Test
    void allocatesBandwidthFairlyAcrossVariableCostFlows() {
        DeficitRoundRobinScheduler<String> drr = new DeficitRoundRobinScheduler<>();
        drr.registerFlow("small-packets", 500);
        drr.registerFlow("large-packets", 500);

        // small-packets sends 100-byte tasks; large-packets sends 500-byte tasks
        for (int i = 0; i < 50; i++) {
            drr.enqueue("small-packets", "s-" + i, 100);
        }
        for (int i = 0; i < 10; i++) {
            drr.enqueue("large-packets", "l-" + i, 500);
        }

        // First 12 dispatches: 5 small (500B), 1 large (500B), 5 small (500B), 1 large (500B)
        Map<String, Long> bytesByFlow = new HashMap<>();
        for (int i = 0; i < 12; i++) {
            DrrTask<String> task = drr.pollTask().orElseThrow();
            bytesByFlow.merge(task.flowId(), task.cost(), Long::sum);
        }

        assertEquals(1000L, bytesByFlow.get("small-packets"));
        assertEquals(1000L, bytesByFlow.get("large-packets"));
    }

    @Test
    void carriesUnusedDeficitAcrossRoundsForLargeTasks() {
        DeficitRoundRobinScheduler<String> drr = new DeficitRoundRobinScheduler<>();
        drr.registerFlow("jumbo", 300);
        drr.registerFlow("normal", 300);

        drr.enqueue("jumbo", "j-700", 700); // needs 3 rounds (300 -> 600 -> 900)
        drr.enqueue("normal", "n-1", 300);
        drr.enqueue("normal", "n-2", 300);
        drr.enqueue("normal", "n-3", 300);

        // Round 1: jumbo cannot send (deficit=300), normal sends n-1 (300)
        assertEquals(Optional.of("n-1"), drr.poll());
        assertEquals(300L, drr.deficitOf("jumbo"));

        // Round 2: jumbo cannot send (deficit=600), normal sends n-2 (300)
        assertEquals(Optional.of("n-2"), drr.poll());
        assertEquals(600L, drr.deficitOf("jumbo"));

        // Round 3: jumbo reaches deficit=900 -> sends j-700 and drains (deficit resets to 0)
        assertEquals(Optional.of("j-700"), drr.poll());
        assertEquals(0L, drr.deficitOf("jumbo"));
        assertEquals(Optional.of("n-3"), drr.poll());
    }

    @Test
    void respectsDifferentPerFlowQuantaProportionally() {
        DeficitRoundRobinScheduler<String> drr = new DeficitRoundRobinScheduler<>();
        drr.registerFlow("premium", 400);
        drr.registerFlow("standard", 100);

        for (int i = 0; i < 20; i++) {
            drr.enqueue("premium", "p-" + i, 100);
            drr.enqueue("standard", "s-" + i, 100);
        }

        Map<String, Integer> dispatched = new HashMap<>();
        for (int i = 0; i < 15; i++) {
            DrrTask<String> task = drr.pollTask().orElseThrow();
            dispatched.merge(task.flowId(), 1, Integer::sum);
        }

        // 3 rounds: 4 premium + 1 standard per round => 12 premium, 3 standard
        assertEquals(12, dispatched.get("premium"));
        assertEquals(3, dispatched.get("standard"));
    }

    @Test
    void handlesSingleActiveFlowWithCostMuchLargerThanQuantumInConstantTime() {
        DeficitRoundRobinScheduler<String> drr = new DeficitRoundRobinScheduler<>();
        drr.registerFlow("solo", 10);
        drr.enqueue("solo", "huge-job", 1_000_000_000L);

        DrrTask<String> task = drr.pollTask().orElseThrow();
        assertEquals("huge-job", task.payload());
        assertEquals(1_000_000_000L, drr.snapshot().totalCostDispatched());
        assertEquals(0L, drr.deficitOf("solo"));
        assertEquals(Optional.empty(), drr.pollTask());
    }

    @Test
    void supportsDynamicQuantumUpdateFlowRemovalAndValidation() {
        DeficitRoundRobinScheduler<String> drr = new DeficitRoundRobinScheduler<>();
        assertThrows(IllegalArgumentException.class, () -> drr.registerFlow("", 100));
        assertThrows(IllegalArgumentException.class, () -> drr.registerFlow("f1", 0));

        drr.registerFlow("f1", 100);
        drr.registerFlow("f2", 100);
        assertThrows(IllegalArgumentException.class, () -> drr.registerFlow("f1", 200));
        assertThrows(IllegalArgumentException.class, () -> drr.enqueue("missing", "x", 10));
        assertThrows(IllegalArgumentException.class, () -> drr.enqueue("f1", "x", 0));
        assertThrows(NullPointerException.class, () -> drr.enqueue("f1", null, 10));

        drr.updateQuantum("f1", 300);
        drr.enqueue("f1", "a", 250);
        drr.enqueue("f2", "b", 100);
        assertEquals(1, drr.removeFlow("f2"));
        assertEquals(Optional.of("a"), drr.poll());
        assertEquals(0, drr.pendingCount());
    }
}
