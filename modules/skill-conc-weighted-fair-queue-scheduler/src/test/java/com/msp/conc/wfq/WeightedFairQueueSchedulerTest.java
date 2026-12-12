package com.msp.conc.wfq;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class WeightedFairQueueSchedulerTest {

    @Test
    void dispatchesTasksProportionallyToTenantWeights() {
        WeightedFairQueueScheduler<String> scheduler = new WeightedFairQueueScheduler<>();
        scheduler.registerFlow("gold", 3.0);
        scheduler.registerFlow("silver", 2.0);
        scheduler.registerFlow("bronze", 1.0);

        for (int i = 0; i < 60; i++) {
            scheduler.enqueue("gold", "g-" + i);
            scheduler.enqueue("silver", "s-" + i);
            scheduler.enqueue("bronze", "b-" + i);
        }

        // Dispatch first 60 tasks: expected 30 gold, 20 silver, 10 bronze (3:2:1)
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < 60; i++) {
            WfqEntry<String> entry = scheduler.pollEntry().orElseThrow();
            counts.merge(entry.flowId(), 1, Integer::sum);
        }

        assertEquals(30, counts.get("gold"));
        assertEquals(20, counts.get("silver"));
        assertEquals(10, counts.get("bronze"));
    }

    @Test
    void accountsForVariableTaskCostsInVirtualFinishTime() {
        WeightedFairQueueScheduler<String> scheduler = new WeightedFairQueueScheduler<>();
        scheduler.registerFlow("heavy", 2.0);
        scheduler.registerFlow("light", 1.0);

        // heavy task cost=4.0 / weight=2.0 -> finish=2.0
        // light task cost=1.0 / weight=1.0 -> finish=1.0
        double heavyFinish = scheduler.enqueue("heavy", "h1", 4.0);
        double lightFinish = scheduler.enqueue("light", "l1", 1.0);

        assertEquals(2.0, heavyFinish, 1e-9);
        assertEquals(1.0, lightFinish, 1e-9);

        assertEquals(Optional.of("l1"), scheduler.poll());
        assertEquals(Optional.of("h1"), scheduler.poll());
    }

    @Test
    void idleFlowStartsAtCurrentVirtualTimeWithoutHoardingCredit() {
        WeightedFairQueueScheduler<String> scheduler = new WeightedFairQueueScheduler<>();
        scheduler.registerFlow("active", 1.0);
        scheduler.registerFlow("latecomer", 1.0);

        for (int i = 0; i < 10; i++) {
            scheduler.enqueue("active", "a-" + i);
            scheduler.poll();
        }
        assertEquals(10.0, scheduler.virtualTime(), 1e-9);

        // Both enqueue at virtualTime=10.0
        double activeNext = scheduler.enqueue("active", "a-10");
        double lateFinish = scheduler.enqueue("latecomer", "l-0");

        assertEquals(11.0, activeNext, 1e-9);
        assertEquals(11.0, lateFinish, 1e-9);
        // Active enqueued first -> sequence tie-breaker dispatches a-10 then l-0
        assertEquals(Optional.of("a-10"), scheduler.poll());
        assertEquals(Optional.of("l-0"), scheduler.poll());
    }

    @Test
    void supportsDynamicWeightUpdateAndFlowRemoval() {
        WeightedFairQueueScheduler<String> scheduler = new WeightedFairQueueScheduler<>();
        scheduler.registerFlow("t1", 1.0);
        scheduler.registerFlow("t2", 1.0);

        scheduler.updateWeight("t1", 4.0);
        double finishT1 = scheduler.enqueue("t1", "task-1");
        double finishT2 = scheduler.enqueue("t2", "task-2");
        assertTrue(finishT1 < finishT2);

        int discarded = scheduler.removeFlow("t2");
        assertEquals(1, discarded);
        assertEquals(1, scheduler.pendingCount());
        assertEquals(Optional.of("task-1"), scheduler.poll());
        assertEquals(Optional.empty(), scheduler.poll());
    }

    @Test
    void validatesFlowRegistrationAndInputs() {
        WeightedFairQueueScheduler<String> scheduler = new WeightedFairQueueScheduler<>();
        assertThrows(IllegalArgumentException.class, () -> scheduler.registerFlow(" ", 1.0));
        assertThrows(IllegalArgumentException.class, () -> scheduler.registerFlow("a", 0.0));
        assertThrows(IllegalArgumentException.class, () -> scheduler.registerFlow("a", -2.0));

        scheduler.registerFlow("a", 1.0);
        assertThrows(IllegalArgumentException.class, () -> scheduler.registerFlow("a", 2.0));
        assertThrows(IllegalArgumentException.class, () -> scheduler.enqueue("unknown", "x"));
        assertThrows(IllegalArgumentException.class, () -> scheduler.enqueue("a", "x", 0.0));
        assertThrows(NullPointerException.class, () -> scheduler.enqueue("a", null));
    }
}
