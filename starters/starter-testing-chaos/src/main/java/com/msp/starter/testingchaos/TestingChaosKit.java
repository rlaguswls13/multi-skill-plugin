package com.msp.starter.testingchaos;

import com.msp.test.chaosmonkey.ChaosMonkey;
import com.msp.test.clockdriver.TimeTravelClock;
import com.msp.test.ephemeralport.EphemeralPortAllocator;
import com.msp.test.pairwise.PairwiseGenerator;
import com.msp.test.pairwise.ParameterFactor;
import com.msp.test.pairwise.TestCase;
import com.msp.test.softassert.SoftAssertions;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Unified Facade Kit for {@code starter-testing-chaos} (Group G19 — Testing, Chaos &amp; QA Engineering).
 * <p>
 * Aggregates 5 zero-dependency Java 21 testing &amp; resilience modules:
 * <ul>
 *   <li>{@link TimeTravelClock} — deterministic time-travel {@code java.time.Clock} driver</li>
 *   <li>{@link SoftAssertions} — multi-failure soft assertion collector</li>
 *   <li>{@link PairwiseGenerator} — All-Pairs (2-Way) IPO combinatorial test case generator</li>
 *   <li>{@link ChaosMonkey} — deterministic/probabilistic fault &amp; latency injector</li>
 *   <li>{@link EphemeralPortAllocator} — collision-free loopback TCP/UDP ephemeral port allocator</li>
 * </ul>
 */
public final class TestingChaosKit {

    private TestingChaosKit() {
    }

    // --- 1. Time-Travel Clock ---

    public static TimeTravelClock timeTravelClock(Instant initialInstant) {
        return TimeTravelClock.fixedAt(initialInstant);
    }

    public static TimeTravelClock timeTravelClock(Instant initialInstant, ZoneId zone) {
        return TimeTravelClock.fixedAt(initialInstant, zone);
    }

    public static TimeTravelClock timeTravelClockFromEpochMilli(long epochMilli) {
        return TimeTravelClock.fromEpochMilli(epochMilli);
    }

    // --- 2. Soft Assertions ---

    public static SoftAssertions softAssertions() {
        return new SoftAssertions();
    }

    public static void assertSoftly(Consumer<SoftAssertions> block) {
        SoftAssertions.assertSoftly(block);
    }

    // --- 3. Pairwise Combinatorial Generator ---

    public static List<TestCase> pairwise(List<ParameterFactor> factors) {
        return PairwiseGenerator.generate(factors);
    }

    public static List<TestCase> pairwise(Map<String, List<?>> parameterMap) {
        return PairwiseGenerator.generate(parameterMap);
    }

    public static boolean verifyPairwiseCoverage(List<ParameterFactor> factors, List<TestCase> testCases) {
        return PairwiseGenerator.verifyFullPairCoverage(factors, testCases);
    }

    // --- 4. Chaos Exception Monkey ---

    public static ChaosMonkey.Builder chaosMonkey() {
        return ChaosMonkey.builder();
    }

    public static ChaosMonkey deterministicChaosMonkey(long seed, double failureRate) {
        return ChaosMonkey.builder()
                .seed(seed)
                .failureRate(failureRate)
                .build();
    }

    public static ChaosMonkey scheduledChaosMonkey(long... failOnCalls) {
        return ChaosMonkey.builder()
                .failOnCalls(failOnCalls)
                .build();
    }

    // --- 5. Ephemeral Port Allocator ---

    public static int allocateTcpPort() {
        return EphemeralPortAllocator.allocateTcpPort();
    }

    public static List<Integer> allocateTcpPorts(int count) {
        return EphemeralPortAllocator.allocateTcpPorts(count);
    }

    public static int allocateUdpPort() {
        return EphemeralPortAllocator.allocateUdpPort();
    }

    public static List<Integer> allocateUdpPorts(int count) {
        return EphemeralPortAllocator.allocateUdpPorts(count);
    }

    public static boolean isPortAvailable(int port) {
        return EphemeralPortAllocator.isPortAvailable(port);
    }

    public static boolean isUdpPortAvailable(int port) {
        return EphemeralPortAllocator.isUdpPortAvailable(port);
    }
}
