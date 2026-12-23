package com.msp.starter.testingchaos;

import com.msp.test.awaitility.AwaitilityGuard;
import com.msp.test.chaosmonkey.ChaosMonkey;
import com.msp.test.clockdriver.TimeTravelClock;
import com.msp.test.ephemeralport.EphemeralPortAllocator;
import com.msp.test.fuzzmutator.ByteFuzzMutator;
import com.msp.test.httprecorder.HttpVcrRecorder;
import com.msp.test.jsonsnapshot.JsonSnapshotVerifier;
import com.msp.test.krfaker.KoreanFaker;
import com.msp.test.mockdns.MockDnsResolver;
import com.msp.test.mockhttp.MockHttpServer;
import com.msp.test.mocksmtp.MockSmtpServer;
import com.msp.test.pairwise.PairwiseGenerator;
import com.msp.test.pairwise.ParameterFactor;
import com.msp.test.pairwise.TestCase;
import com.msp.test.propcheck.PropertyTester;
import com.msp.test.seededfaker.SeededFaker;
import com.msp.test.bench.MicroBenchmarkHarness;
import com.msp.test.linearize.LinearizabilityChecker;
import com.msp.test.loadgen.OpenLoopLoadGenerator;
import com.msp.test.memassert.MemoryAllocationAsserter;
import com.msp.test.softassert.SoftAssertions;
import com.msp.test.stress.ConcurrencyStressRunner;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Unified Facade Kit for {@code starter-testing-chaos} (Group G19 — Testing, Chaos &amp; QA Engineering).
 * <p>
 * Aggregates 10 zero-dependency Java 21 testing, fuzzing &amp; resilience modules:
 * <ul>
 *   <li>{@link TimeTravelClock} — deterministic time-travel {@code java.time.Clock} driver</li>
 *   <li>{@link SoftAssertions} — multi-failure soft assertion collector</li>
 *   <li>{@link PairwiseGenerator} — All-Pairs (2-Way) IPO combinatorial test case generator</li>
 *   <li>{@link ChaosMonkey} — deterministic/probabilistic fault &amp; latency injector</li>
 *   <li>{@link EphemeralPortAllocator} — collision-free loopback TCP/UDP ephemeral port allocator</li>
 *   <li>{@link PropertyTester} — property-based testing runner with automatic failure shrinking</li>
 *   <li>{@link ByteFuzzMutator} — seedable byte-level fuzzing mutator (bit-flips, splice, crossover)</li>
 *   <li>{@link KoreanFaker} — deterministic Korean realistic persona, address, and BRN generator</li>
 *   <li>{@link SeededFaker} — deterministic global UUID, email, IPv4, date, and weighted enum factory</li>
 *   <li>{@link JsonSnapshotVerifier} — golden-file JSON snapshot verifier with diff reporting</li>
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

    // --- 6. Property-Based Testing with Shrinking ---

    public static PropertyTester propertyTester(long seed) {
        return PropertyTester.withSeed(seed);
    }

    public static PropertyTester propertyTester(long seed, int trials) {
        return PropertyTester.withSeed(seed, trials);
    }

    public static PropertyTester.Builder propertyTesterBuilder() {
        return PropertyTester.builder();
    }

    // --- 7. Byte Fuzz Mutator ---

    public static ByteFuzzMutator byteFuzzMutator(long seed) {
        return ByteFuzzMutator.withSeed(seed);
    }

    public static ByteFuzzMutator byteFuzzMutator(long seed, int maxLength) {
        return ByteFuzzMutator.withSeed(seed, maxLength);
    }

    // --- 8. Korean Realistic Faker ---

    public static KoreanFaker koreanFaker(long seed) {
        return KoreanFaker.withSeed(seed);
    }

    public static boolean isValidKoreanBrn(String businessRegistrationNumber) {
        return KoreanFaker.isValidBusinessRegistrationNumber(businessRegistrationNumber);
    }

    // --- 9. Deterministic Seeded Global Faker ---

    public static SeededFaker seededFaker(long seed) {
        return SeededFaker.withSeed(seed);
    }

    // --- 10. Golden-File JSON Snapshot Verifier ---

    public static JsonSnapshotVerifier jsonSnapshotVerifier(String... ignoredFields) {
        return JsonSnapshotVerifier.builder()
                .ignoreFields(ignoredFields)
                .build();
    }

    public static JsonSnapshotVerifier.Builder jsonSnapshotVerifierBuilder() {
        return JsonSnapshotVerifier.builder();
    }

    // --- 11. HTTP VCR Recorder (Batch 3) ---

    public static HttpVcrRecorder httpVcrRecorder(
            Function<HttpVcrRecorder.HttpExchangeRequest, HttpVcrRecorder.HttpExchangeResponse> upstream) {
        return HttpVcrRecorder.recorder(upstream);
    }

    public static HttpVcrRecorder httpVcrReplayer(List<HttpVcrRecorder.RecordedInteraction> cassette) {
        return HttpVcrRecorder.replayer(cassette);
    }

    public static HttpVcrRecorder httpVcrAuto(
            Function<HttpVcrRecorder.HttpExchangeRequest, HttpVcrRecorder.HttpExchangeResponse> upstream) {
        return HttpVcrRecorder.auto(upstream);
    }

    // --- 12. Mock HTTP Server Lite (Batch 3) ---

    public static MockHttpServer startMockHttpServer() throws IOException {
        return MockHttpServer.start();
    }

    // --- 13. Mock SMTP Inbox Sink (Batch 3) ---

    public static MockSmtpServer startMockSmtpServer() throws IOException {
        return MockSmtpServer.start();
    }

    // --- 14. Mock DNS Resolver Stub (Batch 3) ---

    public static MockDnsResolver mockDnsResolver() {
        return new MockDnsResolver();
    }

    // --- 15. Awaitility Polling Guard (Batch 3) ---

    public static AwaitilityGuard awaitCondition() {
        return AwaitilityGuard.await();
    }

    public static AwaitilityGuard awaitCondition(String alias) {
        return AwaitilityGuard.await(alias);
    }

    // --- 16. Concurrency Stress Runner (Batch 4) ---
    public static ConcurrencyStressRunner.StressReport runStress(int threads, int iterationsPerThread, long timeoutMillis, IntConsumer task) {
        return ConcurrencyStressRunner.run(threads, iterationsPerThread, timeoutMillis, task);
    }

    // --- 17. Linearizability Checker ---
    public static <S, I, O> LinearizabilityChecker.CheckResult checkLinearizability(
            List<LinearizabilityChecker.HistoryOp<I, O>> history, S initialState,
            LinearizabilityChecker.ReferenceModel<S, I, O> model) {
        return LinearizabilityChecker.check(history, initialState, model);
    }

    // --- 18. Micro-Benchmark Harness ---
    public static MicroBenchmarkHarness.BenchmarkResult benchmark(String name, int warmup, int measured, Supplier<?> op) {
        return MicroBenchmarkHarness.measure(name, warmup, measured, op);
    }

    // --- 19. Open-Loop Load Generator ---
    public static OpenLoopLoadGenerator.LoadReport runOpenLoopLoad(int requests, long intervalNanos, LongSupplier clock, Runnable target) {
        return OpenLoopLoadGenerator.run(requests, intervalNanos, clock, target);
    }

    // --- 20. Memory Allocation Asserter ---
    public static MemoryAllocationAsserter.AllocationResult assertAllocatedAtMost(long maxBytes, Runnable action) {
        return MemoryAllocationAsserter.assertAllocatedAtMost(maxBytes, action);
    }

    // --- 21. Chaos Network Proxy Lite (Batch 5) ---
    public static com.msp.test.chaosproxy.ChaosNetworkProxyLite startChaosProxy(String upstreamHost, int upstreamPort)
            throws java.io.IOException {
        return new com.msp.test.chaosproxy.ChaosNetworkProxyLite(upstreamHost, upstreamPort);
    }

    // --- 22. Flaky Test Quarantine Tracker (Batch 5) ---
    public static com.msp.test.flakylog.FlakyTestQuarantineTracker newFlakyTracker(double threshold, int minRuns) {
        return new com.msp.test.flakylog.FlakyTestQuarantineTracker(threshold, minRuns);
    }

    // --- 23. Mutation Operator Lite (Batch 5) ---
    public static List<com.msp.test.mutation.MutationOperatorLite.Mutant> generateMutants(String expression) {
        return com.msp.test.mutation.MutationOperatorLite.generateMutants(expression);
    }

    // --- 24. Boundary Value Generator (Batch 5) ---
    public static List<Long> longBoundaries(long min, long max) {
        return com.msp.test.boundary.BoundaryValueGenerator.longBoundaries(min, max);
    }

    // --- 25. State Machine Model Checker (Batch 5) ---
    public static <S> com.msp.test.modelcheck.StateMachineModelChecker.CheckReport<S> modelCheck(
            S initial, java.util.function.Function<S, List<S>> nexts, java.util.function.Predicate<S> invariant, int maxStates) {
        return com.msp.test.modelcheck.StateMachineModelChecker.check(initial, nexts, invariant, maxStates);
    }

    // --- 26. Idempotency Contract Probe (Batch 6) ---
    public static <R, S> com.msp.test.idempprobe.IdempotencyContractProbe.ProbeReport<R, S> verifyIdempotency(
            int repeatCount, Supplier<R> operation, Supplier<S> stateSnapshotter) {
        return com.msp.test.idempprobe.IdempotencyContractProbe.verify(repeatCount, operation, stateSnapshotter);
    }

    // --- 27. Backward-Compat JSON Probe (Batch 6) ---
    public static com.msp.test.jsoncompat.BackwardCompatJsonProbe.CompatReport checkJsonBackwardCompat(
            java.util.Map<String, ?> baseline, java.util.Map<String, ?> candidate) {
        return com.msp.test.jsoncompat.BackwardCompatJsonProbe.check(baseline, candidate);
    }

    // --- 28. Table-Driven Case Runner (Batch 6) ---
    public static <I, O> com.msp.test.tabletest.TableDrivenCaseRunner.RunReport runTableCases(
            List<com.msp.test.tabletest.TableDrivenCaseRunner.TestCase<I, O>> cases,
            java.util.function.Function<I, O> fn) {
        return com.msp.test.tabletest.TableDrivenCaseRunner.run(cases, fn);
    }

    // --- 29. Deep Object Diff Asserter (Batch 6) ---
    public static List<com.msp.test.deepdiff.DeepObjectDiffAsserter.DiffEntry> deepDiff(Object expected, Object actual) {
        return com.msp.test.deepdiff.DeepObjectDiffAsserter.diff(expected, actual);
    }

    // --- 30. SQL Query Count Asserter (Batch 6) ---
    public static com.msp.test.sqlcount.SqlQueryCountAsserter newSqlQueryCountAsserter() {
        return new com.msp.test.sqlcount.SqlQueryCountAsserter();
    }

    // --- 31. Log Capture Appender Spy (Batch 7) ---
    public static com.msp.test.logspy.LogCaptureAppenderSpy attachLogSpy(String loggerName) {
        return com.msp.test.logspy.LogCaptureAppenderSpy.attach(loggerName);
    }

    // --- 32. Stdout/Stderr Capturer (Batch 7) ---
    public static com.msp.test.stdcapture.StdoutStderrCapturer.CapturedOutput captureStdStreams(Runnable action) {
        return com.msp.test.stdcapture.StdoutStderrCapturer.capture(action);
    }

    // --- 33. Temp File Tree Builder (Batch 7) ---
    public static com.msp.test.filetree.TempFileTreeBuilder newTempFileTree() {
        return new com.msp.test.filetree.TempFileTreeBuilder();
    }

    // --- 34. Fixture Template Loader (Batch 7) ---
    public static String interpolateFixture(String template, java.util.Map<String, ?> variables, boolean strict) {
        return com.msp.test.fixtureloader.FixtureTemplateLoader.interpolate(template, variables, strict);
    }

    // --- 35. Golden CSV Comparator (Batch 7) ---
    public static com.msp.test.goldencsv.GoldenCsvComparator.ComparisonResult compareGoldenCsv(
            String expectedCsv, String actualCsv, double epsilon) {
        return com.msp.test.goldencsv.GoldenCsvComparator.compare(expectedCsv, actualCsv, epsilon);
    }

    // --- 36. Shadow Traffic Comparator (Batch 8) ---
    public static <Req, Res> com.msp.test.shadowcmp.ShadowTrafficComparator<Req, Res> newShadowTrafficComparator(
            java.util.function.Function<Req, Res> primary,
            java.util.function.Function<Req, Res> candidate,
            java.util.function.BiPredicate<Res, Res> equality,
            java.util.concurrent.Executor executor) {
        return new com.msp.test.shadowcmp.ShadowTrafficComparator<>(primary, candidate, equality, executor);
    }

    // --- 37. Performance Regression Gate (Batch 8) ---
    public static com.msp.test.perfgate.PerfRegressionGate.GateResult evaluatePerfRegressionP95(
            double[] baselineSamples, double[] candidateSamples, double maxRegressionRatio) {
        return com.msp.test.perfgate.PerfRegressionGate.evaluateP95(baselineSamples, candidateSamples, maxRegressionRatio);
    }

    // --- 38. Thread Leak Detector (Batch 8) ---
    public static com.msp.test.threadleak.ThreadLeakDetector newThreadLeakDetector() {
        return com.msp.test.threadleak.ThreadLeakDetector.defaultDetector();
    }

    // --- 39. Resource Close Spy Guard (Batch 8) ---
    public static com.msp.test.closespy.ResourceCloseSpyGuard newResourceCloseSpyGuard() {
        return new com.msp.test.closespy.ResourceCloseSpyGuard();
    }

    // --- 40. Retry Rule Verifier Stub (Batch 8) ---
    public static <T> com.msp.test.retryverify.RetryRuleVerifierStub<T> failTimesThenReturn(int failCount, T value) {
        return com.msp.test.retryverify.RetryRuleVerifierStub.failTimesThenReturn(failCount, value);
    }

    // --- 41–45. Batch 9 Expansion ---
    public static com.msp.test.circuitsim.CircuitStateSimulator newCircuitStateSimulator(
            java.time.Clock clock, int failureThreshold, java.time.Duration openDuration, int halfOpenSuccesses) {
        return new com.msp.test.circuitsim.CircuitStateSimulator(clock, failureThreshold, openDuration, halfOpenSuccesses);
    }

    public static com.msp.test.rateprobe.RateLimitBurstProber.ProbeReport probeRateLimitBurst(
            java.util.function.LongPredicate tryAcquireAtMillis, long startMillis, int count) {
        return com.msp.test.rateprobe.RateLimitBurstProber.probeBurst(tryAcquireAtMillis, startMillis, count);
    }

    public static com.msp.test.mojibake.EncodingMojibakeProber.ProbeReport probeEncodingMojibake(
            java.util.function.UnaryOperator<String> pipeline) {
        return com.msp.test.mojibake.EncodingMojibakeProber.verifyRoundTrip(pipeline);
    }

    public static com.msp.test.secpayload.SecurityPayloadCorpus.DefenseReport verifySecurityPayloadsBlocked(
            com.msp.test.secpayload.SecurityPayloadCorpus.Category category,
            java.util.function.Predicate<String> isBlocked) {
        return com.msp.test.secpayload.SecurityPayloadCorpus.verifyAllBlocked(category, isBlocked);
    }

    public static com.msp.test.redosbench.RegexRedosBenchmark.ProbeResult probeRegexRedos(
            String regex, String repeatUnit, int repeatCount, String suffix, long maxCharReads) {
        return com.msp.test.redosbench.RegexRedosBenchmark.probe(regex, repeatUnit, repeatCount, suffix, maxCharReads);
    }

    // --- 46–50. Batch 10 Expansion ---
    public static String renderLatencyCdfAscii(double[] samplesMs, int barWidth) {
        return com.msp.test.cdfplot.LatencyCdfAsciiPlotter.renderAsciiCdf(samplesMs, barWidth);
    }

    public static com.msp.test.mockjwks.MockOauthJwksServer startMockJwksServer(String initialJwksJson)
            throws java.io.IOException {
        return com.msp.test.mockjwks.MockOauthJwksServer.start(initialJwksJson);
    }

    public static com.msp.test.mockwebhook.MockWebhookReceiver startMockWebhookReceiver()
            throws java.io.IOException {
        return com.msp.test.mockwebhook.MockWebhookReceiver.start();
    }

    public static com.msp.test.impactgraph.TestImpactGraphAnalyzer newTestImpactGraph() {
        return new com.msp.test.impactgraph.TestImpactGraphAnalyzer();
    }

    public static com.msp.test.diskfull.ChaosDiskFullOutputStream newChaosDiskFullStream(
            java.io.OutputStream out, long maxBytes) {
        return new com.msp.test.diskfull.ChaosDiskFullOutputStream(out, maxBytes);
    }
}
