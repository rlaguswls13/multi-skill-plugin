package com.msp.sql.saga;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Distributed Saga step execution ledger and reverse-order compensation orchestrator (Pure Java 21).
 */
public final class SagaCompensationLedger {

    public enum SagaStatus {
        COMPLETED, COMPENSATED, COMPENSATION_FAILED
    }

    public record SagaStep(String name, Runnable action, Runnable compensation) {
        public SagaStep {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(action, "action");
            Objects.requireNonNull(compensation, "compensation");
        }
    }

    public record SagaExecutionReport(String sagaId, SagaStatus status,
                                      List<String> executedSteps, List<String> compensatedSteps,
                                      String failedStep, Throwable rootCause,
                                      List<String> compensationErrors) {
    }

    private final List<SagaStep> steps = new ArrayList<>();

    public SagaCompensationLedger step(String name, Runnable action, Runnable compensation) {
        steps.add(new SagaStep(name, action, compensation));
        return this;
    }

    public SagaExecutionReport execute(String sagaId) {
        Objects.requireNonNull(sagaId, "sagaId");
        List<SagaStep> completed = new ArrayList<>();
        List<String> executedNames = new ArrayList<>();

        for (SagaStep step : steps) {
            try {
                step.action().run();
                completed.add(step);
                executedNames.add(step.name());
            } catch (Throwable cause) {
                List<String> compensatedNames = new ArrayList<>();
                List<String> compErrors = new ArrayList<>();
                for (int i = completed.size() - 1; i >= 0; i--) {
                    SagaStep prev = completed.get(i);
                    try {
                        prev.compensation().run();
                        compensatedNames.add(prev.name());
                    } catch (Throwable compEx) {
                        compErrors.add(prev.name() + ": " + compEx.getMessage());
                    }
                }
                SagaStatus status = compErrors.isEmpty() ? SagaStatus.COMPENSATED : SagaStatus.COMPENSATION_FAILED;
                return new SagaExecutionReport(
                        sagaId, status,
                        Collections.unmodifiableList(executedNames),
                        Collections.unmodifiableList(compensatedNames),
                        step.name(), cause,
                        Collections.unmodifiableList(compErrors));
            }
        }

        return new SagaExecutionReport(
                sagaId, SagaStatus.COMPLETED,
                Collections.unmodifiableList(executedNames),
                List.of(), null, null, List.of());
    }
}
