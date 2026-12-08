package com.msp.starter.testingchaos;

import com.msp.test.chaosmonkey.ChaosException;
import com.msp.test.chaosmonkey.ChaosMonkey;
import com.msp.test.clockdriver.TimeTravelClock;
import com.msp.test.pairwise.ParameterFactor;
import com.msp.test.pairwise.TestCase;
import com.msp.test.softassert.MultipleAssertionError;
import com.msp.test.softassert.SoftAssertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TestingChaosKitTest {

    @Test
    void timeTravelClockControlsExpiryDeterministically() {
        Instant t0 = Instant.parse("2026-07-01T09:00:00Z");
        TimeTravelClock clock = TestingChaosKit.timeTravelClock(t0, ZoneId.of("UTC"));
        Instant tokenExpiry = t0.plus(Duration.ofMinutes(5));

        clock.advanceBy(Duration.ofMinutes(4));
        assertFalse(clock.hasReached(tokenExpiry));

        clock.tick(Duration.ofMinutes(1));
        assertTrue(clock.hasReached(tokenExpiry));

        clock.rewindBy(Duration.ofSeconds(30));
        assertFalse(clock.hasReached(tokenExpiry));
    }

    @Test
    void softAssertionsAggregatesAllFailuresInSingleReport() {
        MultipleAssertionError error = assertThrows(MultipleAssertionError.class, () ->
                TestingChaosKit.assertSoftly(softly -> {
                    softly.assertEquals("PAID", "FAILED", "payment status");
                    softly.assertNotNull(null, "transactionId");
                    softly.assertTrue(false, "inventory reserved");
                })
        );

        assertEquals(3, error.getFailureCount());
        assertTrue(error.getMessage().contains("payment status"));
        assertTrue(error.getMessage().contains("transactionId"));
    }

    @Test
    void pairwiseGeneratesCompactSuiteWith100PercentCoverage() {
        List<ParameterFactor> factors = List.of(
                ParameterFactor.of("os", "Linux", "macOS", "Windows"),
                ParameterFactor.of("jdk", "17", "21", "25"),
                ParameterFactor.of("gc", "G1", "ZGC"),
                ParameterFactor.of("tls", "1.2", "1.3")
        );

        List<TestCase> cases = TestingChaosKit.pairwise(factors);

        assertTrue(cases.size() < 36);
        assertTrue(TestingChaosKit.verifyPairwiseCoverage(factors, cases));
    }

    @Test
    void chaosMonkeySupportsSeededAndScheduledResilienceTests() {
        ChaosMonkey scheduled = TestingChaosKit.scheduledChaosMonkey(1, 2);
        AtomicInteger attempts = new AtomicInteger();

        // Retry loop that tolerates 2 transient faults and succeeds on the 3rd attempt
        String result = null;
        for (int i = 0; i < 3; i++) {
            try {
                result = scheduled.execute(() -> "recovered-on-attempt-" + attempts.incrementAndGet());
                break;
            } catch (ChaosException ignored) {
                attempts.incrementAndGet();
            }
        }

        assertEquals("recovered-on-attempt-3", result);
        assertEquals(3, scheduled.stats().totalInvocations());
        assertEquals(2, scheduled.stats().faultCount());
        assertEquals(1, scheduled.stats().successCount());

        ChaosMonkey seededA = TestingChaosKit.deterministicChaosMonkey(12345L, 0.5);
        ChaosMonkey seededB = TestingChaosKit.deterministicChaosMonkey(12345L, 0.5);
        for (int i = 0; i < 10; i++) {
            boolean aOk = runSafely(seededA);
            boolean bOk = runSafely(seededB);
            assertEquals(aOk, bOk);
        }
    }

    @Test
    void ephemeralPortAllocatorProvidesCollisionFreePortsAndAvailabilityChecks() throws IOException {
        List<Integer> tcpPorts = TestingChaosKit.allocateTcpPorts(4);
        assertEquals(4, new HashSet<>(tcpPorts).size());

        int chosenPort = tcpPorts.get(0);
        assertTrue(TestingChaosKit.isPortAvailable(chosenPort));
        try (ServerSocket server = new ServerSocket()) {
            server.setReuseAddress(false);
            server.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), chosenPort));
            assertFalse(TestingChaosKit.isPortAvailable(chosenPort));
        }
        assertTrue(TestingChaosKit.isPortAvailable(chosenPort));

        int udpPort = TestingChaosKit.allocateUdpPort();
        assertTrue(udpPort >= 1 && udpPort <= 65535);
    }

    @Test
    void endToEndCombinedQaScenarioUsingAllFiveSkills() {
        // 1. Allocate isolated local port for mock downstream service
        int mockPort = TestingChaosKit.allocateTcpPort();
        // 2. Deterministic clock for retry backoff window
        TimeTravelClock clock = TestingChaosKit.timeTravelClock(Instant.parse("2026-08-01T00:00:00Z"));
        // 3. Pairwise test matrix for client configurations
        List<ParameterFactor> matrix = List.of(
                ParameterFactor.of("retry", 1, 3),
                ParameterFactor.of("compression", "none", "gzip"),
                ParameterFactor.of("format", "json", "protobuf")
        );
        List<TestCase> suite = TestingChaosKit.pairwise(matrix);
        // 4. Chaos monkey failing every 2nd call
        ChaosMonkey chaos = TestingChaosKit.chaosMonkey()
                .failEveryNthCall(2)
                .build();

        int successes = 0;
        for (int i = 0; i < suite.size(); i++) {
            try {
                chaos.run(() -> {});
                successes++;
            } catch (ChaosException e) {
                clock.advanceBy(Duration.ofSeconds(1));
            }
        }

        // 5. Verify all invariants via SoftAssertions
        SoftAssertions softly = TestingChaosKit.softAssertions();
        softly.assertTrue(mockPort > 0 && mockPort <= 65535, "valid mock port")
                .assertTrue(TestingChaosKit.verifyPairwiseCoverage(matrix, suite), "100% pairwise coverage")
                .assertEquals((long) suite.size(), chaos.stats().totalInvocations(), "all matrix cases executed")
                .assertTrue(successes > 0, "at least one successful execution")
                .assertTrue(clock.elapsedSinceStart().getSeconds() == chaos.stats().faultCount(), "clock advanced per fault");

        assertDoesNotThrow(softly::assertAll);
    }

    private static boolean runSafely(ChaosMonkey monkey) {
        try {
            monkey.maybeFault();
            return true;
        } catch (ChaosException e) {
            return false;
        }
    }
}
