package com.msp.msg.dagworkflow;

import com.msp.msg.dagworkflow.WorkflowResults.TaskStatus;
import com.msp.msg.dagworkflow.WorkflowResults.WorkflowResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class DagWorkflowTest {

    @Test
    void diamondDagExecutesInTopologicalLevelsAndSharesContext() {
        DagWorkflow wf = DagWorkflow.builder()
                .task("fetchOrder", ctx -> 100)
                .task("calcTax", ctx -> ctx.get("fetchOrder", Integer.class) * 0.1, "fetchOrder")
                .task("calcShipping", ctx -> 15.0, "fetchOrder")
                .task("total", ctx ->
                        ctx.get("fetchOrder", Integer.class)
                                + ctx.get("calcTax", Double.class)
                                + ctx.get("calcShipping", Double.class),
                        "calcTax", "calcShipping")
                .build();

        assertEquals(
                List.of(List.of("fetchOrder"), List.of("calcTax", "calcShipping"), List.of("total")),
                wf.executionLevels()
        );

        WorkflowContext ctx = new WorkflowContext();
        WorkflowResult result = wf.execute(ctx);

        assertTrue(result.success());
        assertEquals(125.0, result.taskResults().get("total").output());
        assertEquals(125.0, ctx.get("total", Double.class));
    }

    @Test
    void sameLevelTasksExecuteConcurrentlyOnVirtualThreads() {
        CountDownLatch bothStarted = new CountDownLatch(2);
        DagWorkflow wf = DagWorkflow.builder()
                .task("root", () -> {})
                .task("branchA", ctx -> {
                    bothStarted.countDown();
                    try {
                        assertTrue(bothStarted.await(3, TimeUnit.SECONDS), "branchA and branchB must run in parallel");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                    return Thread.currentThread().isVirtual();
                }, "root")
                .task("branchB", ctx -> {
                    bothStarted.countDown();
                    try {
                        assertTrue(bothStarted.await(3, TimeUnit.SECONDS), "branchA and branchB must run in parallel");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                    return Thread.currentThread().isVirtual();
                }, "root")
                .build();

        WorkflowResult res = wf.execute();
        assertTrue(res.success());
        assertEquals(Boolean.TRUE, res.taskResults().get("branchA").output());
        assertEquals(Boolean.TRUE, res.taskResults().get("branchB").output());
    }

    @Test
    void detectsDirectAndIndirectCyclesViaKahnAlgorithm() {
        assertThrows(IllegalStateException.class, () -> DagWorkflow.builder()
                .task("self", () -> {}, "self")
                .build());

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> DagWorkflow.builder()
                .task("A", () -> {}, "C")
                .task("B", () -> {}, "A")
                .task("C", () -> {}, "B")
                .build());
        assertTrue(ex.getMessage().contains("Cycle detected"));
    }

    @Test
    void rejectsUnknownDependencyAndDuplicateTaskId() {
        assertThrows(IllegalArgumentException.class, () -> DagWorkflow.builder()
                .task("step1", () -> {}, "missingTask")
                .build());

        assertThrows(IllegalArgumentException.class, () -> DagWorkflow.builder()
                .task("dup", () -> {})
                .task("dup", () -> {})
                .build());
    }

    @Test
    void failurePropagatesToDownstreamTasksWhileIndependentBranchCompletes() {
        DagWorkflow wf = DagWorkflow.builder()
                .task("init", ctx -> "ok")
                .task("failingStep", ctx -> {
                    throw new IllegalStateException("payment gateway timeout");
                }, "init")
                .task("downstreamOfFail", ctx -> "should-not-run", "failingStep")
                .task("independentStep", ctx -> "completed", "init")
                .build();

        WorkflowResult res = wf.execute();
        assertFalse(res.success());
        assertEquals(TaskStatus.SUCCEEDED, res.taskResults().get("init").status());
        assertEquals(TaskStatus.FAILED, res.taskResults().get("failingStep").status());
        assertNotNull(res.taskResults().get("failingStep").error());
        assertEquals(TaskStatus.SKIPPED, res.taskResults().get("downstreamOfFail").status());
        assertEquals(TaskStatus.SUCCEEDED, res.taskResults().get("independentStep").status());
    }

    @Test
    void emptyWorkflowSucceedsCleanly() {
        DagWorkflow empty = DagWorkflow.builder().build();
        WorkflowResult res = empty.execute();
        assertTrue(res.success());
        assertTrue(res.executionLevels().isEmpty());
        assertTrue(res.taskResults().isEmpty());
    }
}
