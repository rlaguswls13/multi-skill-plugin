package com.msp.conc.retrybudget;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RetryBudgetGuardTest {

    @Test
    void capsRetriesAndReplenishesOnRequests() {
        var guard = new RetryBudgetGuard(20, 5, 10, 0);
        assertTrue(guard.tryAcquireRetry());
        assertTrue(guard.tryAcquireRetry());
        assertFalse(guard.tryAcquireRetry());

        guard.depositRequest();
        assertFalse(guard.tryAcquireRetry());
        guard.depositRequest();
        assertTrue(guard.tryAcquireRetry());
    }

    @Test
    void ratioFactoryLimitsBurstRetries() {
        var guard = RetryBudgetGuard.withMaxRetryRatio(0.2, 2);
        assertTrue(guard.tryAcquireRetry());
        assertTrue(guard.tryAcquireRetry());
        assertFalse(guard.tryAcquireRetry());
    }

    @Test
    void validatesArguments() {
        assertThrows(IllegalArgumentException.class, () -> RetryBudgetGuard.withMaxRetryRatio(0.0, 1));
        assertThrows(IllegalArgumentException.class, () -> new RetryBudgetGuard(0, 1, 1, 0));
    }
}
