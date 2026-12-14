package com.msp.sql.saga;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SagaCompensationLedgerTest {

    @Test
    void completesAllStepsInOrderWhenNoFailure() {
        List<String> log = new ArrayList<>();
        var report = new SagaCompensationLedger()
                .step("reserve-inventory", () -> log.add("inv+"), () -> log.add("inv-"))
                .step("charge-payment", () -> log.add("pay+"), () -> log.add("pay-"))
                .step("ship-order", () -> log.add("ship+"), () -> log.add("ship-"))
                .execute("saga-1");

        assertEquals(SagaCompensationLedger.SagaStatus.COMPLETED, report.status());
        assertEquals(List.of("inv+", "pay+", "ship+"), log);
        assertEquals(List.of("reserve-inventory", "charge-payment", "ship-order"), report.executedSteps());
        assertTrue(report.compensatedSteps().isEmpty());
    }

    @Test
    void compensatesCompletedStepsInReverseOrderOnFailure() {
        List<String> log = new ArrayList<>();
        var report = new SagaCompensationLedger()
                .step("s1", () -> log.add("do1"), () -> log.add("undo1"))
                .step("s2", () -> log.add("do2"), () -> log.add("undo2"))
                .step("s3", () -> { throw new IllegalStateException("payment declined"); }, () -> log.add("undo3"))
                .execute("saga-2");

        assertEquals(SagaCompensationLedger.SagaStatus.COMPENSATED, report.status());
        assertEquals(List.of("do1", "do2", "undo2", "undo1"), log);
        assertEquals(List.of("s2", "s1"), report.compensatedSteps());
        assertEquals("s3", report.failedStep());
        assertNotNull(report.rootCause());
    }

    @Test
    void recordsCompensationFailuresAndContinuesRemainingCompensations() {
        List<String> log = new ArrayList<>();
        var report = new SagaCompensationLedger()
                .step("s1", () -> log.add("do1"), () -> log.add("undo1"))
                .step("s2", () -> log.add("do2"), () -> { throw new RuntimeException("comp2 failed"); })
                .step("s3", () -> { throw new RuntimeException("step3 failed"); }, () -> {})
                .execute("saga-3");

        assertEquals(SagaCompensationLedger.SagaStatus.COMPENSATION_FAILED, report.status());
        assertEquals(List.of("s1"), report.compensatedSteps());
        assertEquals(1, report.compensationErrors().size());
        assertTrue(log.contains("undo1"));
    }

    @Test
    void firstStepFailureNeedsNoCompensation() {
        var report = new SagaCompensationLedger()
                .step("s1", () -> { throw new RuntimeException("boom"); }, () -> fail("must not compensate"))
                .execute("saga-4");

        assertEquals(SagaCompensationLedger.SagaStatus.COMPENSATED, report.status());
        assertTrue(report.executedSteps().isEmpty());
        assertTrue(report.compensatedSteps().isEmpty());
    }

    @Test
    void emptySagaCompletesImmediately() {
        var report = new SagaCompensationLedger().execute("saga-empty");
        assertEquals(SagaCompensationLedger.SagaStatus.COMPLETED, report.status());
    }
}
