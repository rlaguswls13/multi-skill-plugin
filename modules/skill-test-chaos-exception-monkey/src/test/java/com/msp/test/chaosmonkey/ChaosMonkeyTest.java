package com.msp.test.chaosmonkey;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChaosMonkeyTest {

    @Test
    void seededFailureRateProducesExactReproducibleFaultSequence() {
        ChaosMonkey m1 = ChaosMonkey.builder().seed(42L).failureRate(0.4).build();
        ChaosMonkey m2 = ChaosMonkey.builder().seed(42L).failureRate(0.4).build();

        List<Boolean> seq1 = new ArrayList<>();
        List<Boolean> seq2 = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            seq1.add(invoke(m1));
            seq2.add(invoke(m2));
        }

        assertEquals(seq1, seq2);
        assertEquals(50, m1.stats().totalInvocations());
        assertTrue(m1.stats().faultCount() > 0 && m1.stats().successCount() > 0);
        assertEquals(m1.stats().faultCount() + m1.stats().successCount(), m1.stats().totalInvocations());
    }

    @Test
    void scheduledFailOnCallsFailsAtExactInvocationNumbers() {
        ChaosMonkey monkey = ChaosMonkey.builder()
                .failOnCalls(2, 4)
                .build();

        assertEquals("ok-1", monkey.execute(() -> "ok-1"));
        ChaosException ex2 = assertThrows(ChaosException.class, () -> monkey.execute(() -> "ok-2"));
        assertEquals(2L, ex2.getInvocationNumber());
        assertEquals("ok-3", monkey.execute(() -> "ok-3"));
        ChaosException ex4 = assertThrows(ChaosException.class, () -> monkey.execute(() -> "ok-4"));
        assertEquals(4L, ex4.getInvocationNumber());
        assertEquals("ok-5", monkey.execute(() -> "ok-5"));

        ChaosStats stats = monkey.stats();
        assertEquals(5, stats.totalInvocations());
        assertEquals(2, stats.faultCount());
        assertEquals(3, stats.successCount());
        assertEquals(0.4, stats.actualFaultRate(), 1e-9);
    }

    @Test
    void failEveryNthCallTriggersPeriodically() {
        ChaosMonkey monkey = ChaosMonkey.builder()
                .failEveryNthCall(3)
                .exceptionSupplier(() -> new IllegalStateException("downstream timeout"))
                .build();

        List<Integer> failedCalls = new ArrayList<>();
        for (int i = 1; i <= 9; i++) {
            try {
                monkey.run(() -> {});
            } catch (IllegalStateException e) {
                assertEquals("downstream timeout", e.getMessage());
                failedCalls.add(i);
            }
        }

        assertEquals(List.of(3, 6, 9), failedCalls);
    }

    @Test
    void latencyInjectionTracksCumulativeDelayUsingSleeper() {
        List<Long> recordedSleeps = new ArrayList<>();
        ChaosMonkey monkey = ChaosMonkey.builder()
                .seed(7L)
                .latency(Duration.ofMillis(50), Duration.ofMillis(100))
                .sleeper(recordedSleeps::add)
                .build();

        for (int i = 0; i < 5; i++) {
            monkey.maybeFault();
        }

        assertEquals(5, recordedSleeps.size());
        long sum = 0;
        for (long ms : recordedSleeps) {
            assertTrue(ms >= 50 && ms <= 100, "Delay out of range: " + ms);
            sum += ms;
        }
        assertEquals(sum, monkey.stats().totalInjectedLatencyMillis());
    }

    @Test
    void disableBypassesChaosAndResetRestoresSeededState() {
        ChaosMonkey monkey = ChaosMonkey.builder()
                .seed(99L)
                .failureRate(1.0)
                .build();

        monkey.disable();
        assertFalse(monkey.isEnabled());
        assertEquals("safe", monkey.execute(() -> "safe"));
        assertEquals(0, monkey.stats().totalInvocations());

        monkey.enable();
        assertTrue(monkey.isEnabled());
        assertThrows(ChaosException.class, monkey::maybeFault);
        assertEquals(1, monkey.stats().faultCount());

        monkey.reset();
        assertEquals(0, monkey.stats().totalInvocations());
        assertEquals(0, monkey.stats().faultCount());
        assertEquals(0.0, monkey.stats().actualFaultRate(), 1e-9);
    }

    @Test
    void invalidBuilderConfigurationThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> ChaosMonkey.builder().failureRate(-0.1));
        assertThrows(IllegalArgumentException.class, () -> ChaosMonkey.builder().failureRate(1.1));
        assertThrows(IllegalArgumentException.class, () -> ChaosMonkey.builder().failureRate(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> ChaosMonkey.builder().failOnCalls(0));
        assertThrows(IllegalArgumentException.class, () -> ChaosMonkey.builder().failEveryNthCall(0));
        assertThrows(IllegalArgumentException.class, () ->
                ChaosMonkey.builder().latency(Duration.ofMillis(100), Duration.ofMillis(50)));
        assertThrows(IllegalArgumentException.class, () ->
                ChaosMonkey.builder().fixedLatency(Duration.ofMillis(-1)));
    }

    private static boolean invoke(ChaosMonkey monkey) {
        try {
            monkey.maybeFault();
            return true;
        } catch (ChaosException e) {
            return false;
        }
    }
}
