package com.msp.test.tabletest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Pure Java Go-style Table-Driven Test Case Runner.
 * Runs all test cases without short-circuiting and aggregates every mismatch or exception into a structured report.
 */
public final class TableDrivenCaseRunner {

    public record TestCase<I, O>(String name, I input, O expected) {}

    public record CaseFailure(String caseName, String message) {}

    public record RunReport(int totalCases, int passedCases, List<CaseFailure> failures) {
        public boolean allPassed() {
            return failures.isEmpty();
        }

        public void assertAllPassed() {
            if (!allPassed()) {
                StringBuilder sb = new StringBuilder("Table-driven test failures (")
                        .append(failures.size()).append('/').append(totalCases).append("):\n");
                for (CaseFailure f : failures) {
                    sb.append(" - [").append(f.caseName()).append("] ").append(f.message()).append('\n');
                }
                throw new AssertionError(sb.toString());
            }
        }
    }

    private TableDrivenCaseRunner() {
    }

    public static <I, O> RunReport run(List<TestCase<I, O>> cases, Function<I, O> functionUnderTest) {
        Objects.requireNonNull(cases, "cases");
        Objects.requireNonNull(functionUnderTest, "functionUnderTest");
        int passed = 0;
        List<CaseFailure> failures = new ArrayList<>();
        for (TestCase<I, O> tc : cases) {
            try {
                O actual = functionUnderTest.apply(tc.input());
                if (Objects.equals(tc.expected(), actual)) {
                    passed++;
                } else {
                    failures.add(new CaseFailure(tc.name(), "expected=" + tc.expected() + ", actual=" + actual));
                }
            } catch (Throwable t) {
                failures.add(new CaseFailure(tc.name(), "threw " + t.getClass().getSimpleName() + ": " + t.getMessage()));
            }
        }
        return new RunReport(cases.size(), passed, List.copyOf(failures));
    }
}
