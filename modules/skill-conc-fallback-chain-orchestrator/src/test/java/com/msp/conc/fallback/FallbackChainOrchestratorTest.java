package com.msp.conc.fallback;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FallbackChainOrchestratorTest {

    @Test
    void fallsBackToSecondaryOnFailure() throws Exception {
        var chain = new FallbackChainOrchestrator<String>()
                .addStep("primary", () -> { throw new IOException("timeout"); })
                .addStep("cache", () -> "cached-value")
                .addStep("default", () -> "fallback");

        var outcome = chain.execute();
        assertEquals("cache", outcome.winningStep());
        assertEquals("cached-value", outcome.value());
        assertEquals(List.of("primary"), outcome.failedSteps());
    }

    @Test
    void abortsImmediatelyOnNonRecoverableException() {
        var chain = new FallbackChainOrchestrator<String>()
                .recoverOn(e -> e instanceof IOException)
                .addStep("primary", () -> { throw new IllegalArgumentException("bad input"); })
                .addStep("backup", () -> "ok");

        assertThrows(IllegalArgumentException.class, chain::execute);
    }

    @Test
    void throwsLastExceptionWhenAllStepsFail() {
        var chain = new FallbackChainOrchestrator<String>()
                .addStep("s1", () -> { throw new IOException("e1"); })
                .addStep("s2", () -> { throw new IllegalStateException("e2"); });

        IllegalStateException ex = assertThrows(IllegalStateException.class, chain::execute);
        assertEquals("e2", ex.getMessage());
    }
}
