package com.msp.obs.budgetgate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ErrorBudgetPolicyGateTest {

    private final ErrorBudgetPolicyGate gate = new ErrorBudgetPolicyGate(0.999, 0.25, 0.05, 14.4);

    @Test
    void allowsHealthyTrafficAndWarnsWhenLow() {
        var ok = gate.evaluate(100_000, 10, 0.5); // 10% consumed, 90% remaining
        assertEquals(ErrorBudgetPolicyGate.Decision.ALLOW, ok.decision());
        assertEquals(0.9, ok.remainingBudgetRatio(), 1e-6);

        var warn = gate.evaluate(100_000, 80, 1.0); // 80% consumed, 20% remaining
        assertEquals(ErrorBudgetPolicyGate.Decision.WARN, warn.decision());
    }

    @Test
    void freezesWhenBudgetExhaustedOrBurnRateSpikes() {
        var exhausted = gate.evaluate(100_000, 100, 1.0); // 100% consumed
        assertEquals(ErrorBudgetPolicyGate.Decision.FREEZE, exhausted.decision());

        var spike = gate.evaluate(100_000, 5, 15.0);
        assertEquals(ErrorBudgetPolicyGate.Decision.FREEZE, spike.decision());
    }

    @Test
    void rejectsInvalidSloTarget() {
        assertThrows(IllegalArgumentException.class, () -> new ErrorBudgetPolicyGate(1.0, 0.2, 0.05, 10.0));
    }
}
