package com.msp.sys.shutdownorder;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderedShutdownHookRunnerTest {

    @Test
    void runsHooksInAscendingPriorityOrder() {
        List<String> order = new ArrayList<>();
        var runner = new OrderedShutdownHookRunner()
                .register("db-pool", 30, () -> order.add("db-pool"))
                .register("http-server", 10, () -> order.add("http-server"))
                .register("kafka-consumer", 20, () -> order.add("kafka-consumer"));

        var results = runner.runAll();
        assertEquals(List.of("http-server", "kafka-consumer", "db-pool"), order);
        assertTrue(results.stream().allMatch(OrderedShutdownHookRunner.HookResult::succeeded));
    }

    @Test
    void isolatesHookFailuresAndContinuesRemainingHooks() {
        List<String> executed = new ArrayList<>();
        var runner = new OrderedShutdownHookRunner()
                .register("first", 1, () -> { throw new RuntimeException("boom"); })
                .register("second", 2, () -> executed.add("second"));

        var results = runner.runAll();
        assertFalse(results.get(0).succeeded());
        assertTrue(results.get(1).succeeded());
        assertEquals(List.of("second"), executed);
    }

    @Test
    void createsNamedJvmShutdownThread() {
        var t = new OrderedShutdownHookRunner().createJvmShutdownThread();
        assertEquals("ordered-shutdown-runner", t.getName());
    }
}
