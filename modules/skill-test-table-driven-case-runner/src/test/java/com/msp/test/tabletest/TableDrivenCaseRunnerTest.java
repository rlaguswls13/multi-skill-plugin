package com.msp.test.tabletest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TableDrivenCaseRunnerTest {

    @Test
    void passesWhenAllCasesMatch() {
        var cases = List.of(
                new TableDrivenCaseRunner.TestCase<>("zero", 0, 0),
                new TableDrivenCaseRunner.TestCase<>("pos", 3, 9),
                new TableDrivenCaseRunner.TestCase<>("neg", -4, 16)
        );
        var report = TableDrivenCaseRunner.run(cases, x -> x * x);
        assertTrue(report.allPassed());
        assertEquals(3, report.passedCases());
        assertDoesNotThrow(report::assertAllPassed);
    }

    @Test
    void collectsAllMismatchesAndExceptionsWithoutShortCircuit() {
        var cases = List.of(
                new TableDrivenCaseRunner.TestCase<>("ok", 2, 5),
                new TableDrivenCaseRunner.TestCase<>("mismatch", 5, 3),
                new TableDrivenCaseRunner.TestCase<>("div0", 0, 0)
        );
        var report = TableDrivenCaseRunner.run(cases, x -> 10 / x);
        assertFalse(report.allPassed());
        assertEquals(1, report.passedCases());
        assertEquals(2, report.failures().size());
        assertThrows(AssertionError.class, report::assertAllPassed);
    }

    @Test
    void handlesEmptyCaseList() {
        var report = TableDrivenCaseRunner.run(List.<TableDrivenCaseRunner.TestCase<Integer, Integer>>of(), x -> x);
        assertTrue(report.allPassed());
        assertEquals(0, report.totalCases());
    }
}
