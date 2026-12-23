package com.msp.conc.parallelsaga;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AsyncParallelSagaRunnerTest {

    @Test
    void completesAllBranchesWithoutCompensationOnSuccess() {
        List<String> comp = Collections.synchronizedList(new ArrayList<>());
        var res = AsyncParallelSagaRunner.executeParallel(List.of(
                new AsyncParallelSagaRunner.SagaStep("pay", () -> "ok", () -> comp.add("pay")),
                new AsyncParallelSagaRunner.SagaStep("inv", () -> "ok", () -> comp.add("inv"))
        ));
        assertTrue(res.succeeded());
        assertEquals(2, res.completedSteps().size());
        assertTrue(comp.isEmpty());
    }

    @Test
    void compensatesCompletedStepsWhenAnyBranchFails() {
        List<String> comp = Collections.synchronizedList(new ArrayList<>());
        var res = AsyncParallelSagaRunner.executeParallel(List.of(
                new AsyncParallelSagaRunner.SagaStep("pay", () -> "ok", () -> comp.add("refund")),
                new AsyncParallelSagaRunner.SagaStep("ship", () -> { throw new IllegalStateException("out of stock"); }, () -> comp.add("cancel"))
        ));
        assertFalse(res.succeeded());
        assertNotNull(res.error());
        assertEquals(List.of("refund"), comp);
    }

    @Test
    void handlesEmptySagaCleanly() {
        var res = AsyncParallelSagaRunner.executeParallel(List.of());
        assertTrue(res.succeeded());
        assertTrue(res.completedSteps().isEmpty());
    }
}
