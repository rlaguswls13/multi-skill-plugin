package com.msp.time.errorbudget;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SloErrorBudgetCalculatorTest {

    @Test
    void calculatesExactAllowedDowntimeForCommonSloTiers() {
        Duration thirtyDays = Duration.ofDays(30);

        // 99.9% of 30 days = 2,592 seconds = 43m 12s
        assertEquals(Duration.ofSeconds(2592), SloErrorBudgetCalculator.allowedDowntime(99.9, thirtyDays));
        // 99.95% of 30 days = 1,296 seconds = 21m 36s
        assertEquals(Duration.ofSeconds(1296), SloErrorBudgetCalculator.allowedDowntime(99.95, thirtyDays));
        // 99.99% of 30 days = 259.2 seconds = 4m 19s 200ms
        assertEquals(Duration.ofMillis(259_200), SloErrorBudgetCalculator.allowedDowntime(99.99, thirtyDays));
    }

    @Test
    void evaluatesTimeBasedErrorBudgetRemainingAndExhaustion() {
        Duration thirtyDays = Duration.ofDays(30);

        ErrorBudgetReport healthy = SloErrorBudgetCalculator.evaluateTimeBased(99.9, thirtyDays, Duration.ofSeconds(1296));
        assertFalse(healthy.exhausted());
        assertEquals(Duration.ofSeconds(1296), healthy.remainingDowntime());
        assertEquals(50.0, healthy.consumedPercent(), 0.001);
        assertEquals(50.0, healthy.remainingBudgetPercent(), 0.001);

        ErrorBudgetReport exhausted = SloErrorBudgetCalculator.evaluateTimeBased(99.9, thirtyDays, Duration.ofMinutes(50));
        assertTrue(exhausted.exhausted());
        assertEquals(Duration.ZERO, exhausted.remainingDowntime());
        assertTrue(exhausted.remainingBudgetPercent() < 0.0);
    }

    @Test
    void calculatesBurnRateAndTimeToExhaustion() {
        // SLO 99.9% (error budget 0.001), observed 1.44% (0.0144) -> burn rate 14.4x
        double burnRate = SloErrorBudgetCalculator.calculateBurnRate(99.9, 0.0144);
        assertEquals(14.4, burnRate, 1e-9);

        // From counts: 144 errors out of 10,000 requests -> 14.4x
        assertEquals(14.4, SloErrorBudgetCalculator.calculateBurnRateFromCounts(99.9, 10_000, 144), 1e-9);

        // 30d / 14.4 = 50 hours
        Optional<Duration> tte = SloErrorBudgetCalculator.estimateTimeToExhaustion(Duration.ofDays(30), 14.4);
        assertEquals(Optional.of(Duration.ofHours(50)), tte);

        // Zero burn rate -> never exhausts
        assertTrue(SloErrorBudgetCalculator.estimateTimeToExhaustion(Duration.ofDays(30), 0.0).isEmpty());
    }

    @Test
    void multiWindowFastAndSlowBurnAlertsRequireBothWindows() {
        Duration thirtyDays = Duration.ofDays(30);

        // Fast burn: both 5m and 1h >= 14.4x -> CRITICAL firing
        MultiWindowBurnRateAlert critical = SloErrorBudgetCalculator.evaluateFastBurn(99.9, thirtyDays, 0.02, 0.015);
        assertTrue(critical.firing());
        assertEquals(BurnRateSeverity.CRITICAL, critical.severity());
        assertEquals(20.0, critical.shortWindowBurnRate(), 1e-6);
        assertEquals(15.0, critical.longWindowBurnRate(), 1e-6);

        // Resolved spike: 1h still high, 5m recovered -> NOT firing (prevents stale alerts)
        MultiWindowBurnRateAlert recovered = SloErrorBudgetCalculator.evaluateFastBurn(99.9, thirtyDays, 0.001, 0.015);
        assertFalse(recovered.firing());
        assertEquals(BurnRateSeverity.OK, recovered.severity());

        // Slow burn: both 30m and 6h >= 6.0x -> WARNING firing
        MultiWindowBurnRateAlert slow = SloErrorBudgetCalculator.evaluateSlowBurn(99.9, thirtyDays, 0.007, 0.006);
        assertTrue(slow.firing());
        assertEquals(BurnRateSeverity.WARNING, slow.severity());
    }

    @Test
    void rejectsInvalidSloAndErrorRates() {
        Duration thirtyDays = Duration.ofDays(30);
        assertThrows(IllegalArgumentException.class, () -> SloErrorBudgetCalculator.allowedDowntime(100.0, thirtyDays));
        assertThrows(IllegalArgumentException.class, () -> SloErrorBudgetCalculator.allowedDowntime(0.0, thirtyDays));
        assertThrows(IllegalArgumentException.class, () -> SloErrorBudgetCalculator.allowedDowntime(99.9, Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> SloErrorBudgetCalculator.calculateBurnRate(99.9, -0.01));
        assertThrows(IllegalArgumentException.class, () -> SloErrorBudgetCalculator.calculateBurnRate(99.9, 1.5));
        assertThrows(IllegalArgumentException.class, () -> SloErrorBudgetCalculator.calculateBurnRateFromCounts(99.9, 0, 0));
    }
}
