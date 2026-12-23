package com.msp.starter.testingchaos;

import com.msp.test.chaosmonkey.ChaosException;
import com.msp.test.chaosmonkey.ChaosMonkey;
import com.msp.test.clockdriver.TimeTravelClock;
import com.msp.test.fuzzmutator.ByteFuzzMutator;
import com.msp.test.jsonsnapshot.JsonSnapshotVerifier;
import com.msp.test.jsonsnapshot.SnapshotVerificationResult;
import com.msp.test.krfaker.KoreanFaker;
import com.msp.test.krfaker.KoreanPerson;
import com.msp.test.pairwise.ParameterFactor;
import com.msp.test.pairwise.TestCase;
import com.msp.test.propcheck.PropertyResult;
import com.msp.test.propcheck.PropertyTester;
import com.msp.test.seededfaker.SeededFaker;
import com.msp.test.softassert.MultipleAssertionError;
import com.msp.test.softassert.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

    // --- Batch 2 Integration Tests ---

    enum Tier {
        FREE, PRO, ENTERPRISE
    }

    @Test
    void propertyTesterViaFacadeShrinksFailingCounterexample() {
        PropertyTester tester = TestingChaosKit.propertyTester(42L, 200);
        PropertyResult<Integer> result = tester.check(PropertyTester.ints(0, 5000), n -> n < 100);

        assertFalse(result.passed());
        assertEquals(100, result.minimalCounterexample());
        assertTrue(result.shrinkSteps() > 0);
    }

    @Test
    void byteFuzzMutatorViaFacadeProducesDeterministicCorpusAndCrossover() {
        byte[] payloadA = "{\"cmd\":\"transfer\",\"amount\":100}".getBytes(StandardCharsets.UTF_8);
        byte[] payloadB = "{\"cmd\":\"refund\",\"amount\":50}".getBytes(StandardCharsets.UTF_8);

        ByteFuzzMutator m1 = TestingChaosKit.byteFuzzMutator(2026L);
        ByteFuzzMutator m2 = TestingChaosKit.byteFuzzMutator(2026L);

        assertArrayEquals(m1.mutateHavoc(payloadA, 4), m2.mutateHavoc(payloadA, 4));
        assertArrayEquals(m1.crossover(payloadA, payloadB), m2.crossover(payloadA, payloadB));
    }

    @Test
    void koreanFakerViaFacadeGeneratesValidRealisticPersonasAndBrn() {
        KoreanFaker fakerA = TestingChaosKit.koreanFaker(82L);
        KoreanFaker fakerB = TestingChaosKit.koreanFaker(82L);

        KoreanPerson p1 = fakerA.person();
        KoreanPerson p2 = fakerB.person();

        assertEquals(p1, p2);
        assertTrue(p1.phoneNumber().startsWith("010-"));
        assertTrue(p1.address().postalCode().matches("\\d{5}"));
        assertTrue(TestingChaosKit.isValidKoreanBrn(p1.businessRegistrationNumber()));
    }

    @Test
    void seededFakerViaFacadeProducesReproducibleGlobalTestData() {
        SeededFaker f1 = TestingChaosKit.seededFaker(9001L);
        SeededFaker f2 = TestingChaosKit.seededFaker(9001L);

        assertEquals(f1.uuid(), f2.uuid());
        assertEquals(f1.email("qa.dev"), f2.email("qa.dev"));
        assertEquals(f1.ipv4(), f2.ipv4());
        assertEquals(
                f1.localDate(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
                f2.localDate(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31))
        );
        Tier chosen = f1.weightedEnumChoice(Map.of(Tier.FREE, 0.7, Tier.PRO, 0.25, Tier.ENTERPRISE, 0.05));
        assertNotNull(chosen);
    }

    @Test
    void jsonSnapshotVerifierViaFacadeUpdatesAndVerifiesGoldenFile(@TempDir Path tempDir) {
        Path golden = tempDir.resolve("persona-snapshot.json");
        KoreanPerson person = TestingChaosKit.koreanFaker(101L).person();
        String jsonV1 = """
                {
                  "requestId": "req-1",
                  "timestamp": "2026-07-01T00:00:00Z",
                  "name": "%s",
                  "brn": "%s",
                  "postalCode": "%s"
                }
                """.formatted(person.fullName(), person.businessRegistrationNumber(), person.address().postalCode());
        String jsonV2 = """
                {
                  "postalCode": "%s",
                  "brn": "%s",
                  "name": "%s",
                  "timestamp": "2026-07-02T12:00:00Z",
                  "requestId": "req-2"
                }
                """.formatted(person.address().postalCode(), person.businessRegistrationNumber(), person.fullName());

        JsonSnapshotVerifier updater = TestingChaosKit.jsonSnapshotVerifierBuilder()
                .ignoreFields("requestId", "timestamp")
                .updateSnapshots(true)
                .build();
        SnapshotVerificationResult updated = updater.assertMatches(golden, jsonV1);
        assertTrue(updated.updated());

        JsonSnapshotVerifier verifier = TestingChaosKit.jsonSnapshotVerifier("requestId", "timestamp");
        SnapshotVerificationResult verified = verifier.assertMatches(golden, jsonV2);
        assertTrue(verified.matched());
        assertFalse(verified.updated());
    }

    // --- Batch 3 Integration Tests ---

    @Test
    void httpVcrRecorderViaFacadeRecordsAndReplays() {
        var recorder = TestingChaosKit.httpVcrRecorder(req ->
                com.msp.test.httprecorder.HttpVcrRecorder.HttpExchangeResponse.of(200, "vcr:" + req.uri()));
        var req = com.msp.test.httprecorder.HttpVcrRecorder.HttpExchangeRequest.of("GET", "/v3/status");
        assertEquals("vcr:/v3/status", recorder.execute(req).body());

        var replayer = TestingChaosKit.httpVcrReplayer(recorder.interactions());
        assertEquals("vcr:/v3/status", replayer.execute(req).body());
    }

    @Test
    void mockHttpAndSmtpAndDnsAndAwaitViaFacade() throws Exception {
        try (var http = TestingChaosKit.startMockHttpServer();
             var smtp = TestingChaosKit.startMockSmtpServer()) {
            http.when("GET", "/ready").respondJson(200, "{\"ready\":true}");
            var client = java.net.http.HttpClient.newHttpClient();
            var resp = client.send(
                    java.net.http.HttpRequest.newBuilder(http.uri("/ready")).GET().build(),
                    java.net.http.HttpResponse.BodyHandlers.ofString());
            assertEquals(200, resp.statusCode());
            assertTrue(smtp.port() > 0);
        }

        var dns = TestingChaosKit.mockDnsResolver().addA("api.test.local", "127.0.0.1");
        assertEquals(List.of("127.0.0.1"), dns.resolveA("api.test.local"));

        java.util.concurrent.atomic.AtomicInteger ticks = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicLong fakeNanos = new java.util.concurrent.atomic.AtomicLong();
        TestingChaosKit.awaitCondition("batch3-ready")
                .atMost(Duration.ofMillis(100))
                .pollInterval(Duration.ofMillis(10))
                .withClockAndSleeper(fakeNanos::get, d -> fakeNanos.addAndGet(d.toNanos()))
                .until(() -> ticks.incrementAndGet() >= 3);
        assertEquals(3, ticks.get());
    }

    @Test
    void batch4TestingSkillsViaFacade() {
        assertTrue(TestingChaosKit.runStress(2, 10, 2000, i -> {}).succeeded());
        assertTrue(TestingChaosKit.checkLinearizability(List.of(), 0, (s, i) ->
                new com.msp.test.linearize.LinearizabilityChecker.Transition<>(s, s)).linearizable());
        assertEquals(10, TestingChaosKit.benchmark("noop", 2, 10, () -> 1 + 1).measuredIterations());
        java.util.concurrent.atomic.AtomicLong clk = new java.util.concurrent.atomic.AtomicLong();
        assertEquals(3, TestingChaosKit.runOpenLoopLoad(3, 1_000, clk::get, () -> clk.addAndGet(500)).totalRequests());
        assertNotNull(TestingChaosKit.assertAllocatedAtMost(8192, () -> {}));
    }

    @Test
    void batch5TestingSkillsViaFacade() throws Exception {
        try (var proxy = TestingChaosKit.startChaosProxy("127.0.0.1", 1)) {
            assertTrue(proxy.listenPort() > 0);
        }
        var flaky = TestingChaosKit.newFlakyTracker(0.5, 2);
        flaky.recordOutcome("t1", true);
        flaky.recordOutcome("t1", false);
        assertTrue(flaky.evaluate("t1").quarantined());

        assertFalse(TestingChaosKit.generateMutants("a == b").isEmpty());
        assertTrue(TestingChaosKit.longBoundaries(0, 10).contains(11L));
        assertTrue(TestingChaosKit.modelCheck(0, s -> s < 2 ? List.of(s + 1) : List.of(), s -> s < 5, 10).invariantHeld());
    }

    @Test
    void batch6TestingSkillsViaFacade() {
        assertTrue(TestingChaosKit.verifyIdempotency(3, () -> "ok", () -> 1).idempotent());
        assertTrue(TestingChaosKit.checkJsonBackwardCompat(
                java.util.Map.of("id", 1), java.util.Map.of("id", 1, "v", 2)).compatible());
        assertTrue(TestingChaosKit.runTableCases(List.of(
                new com.msp.test.tabletest.TableDrivenCaseRunner.TestCase<>("c1", 2, 4)), x -> x * 2).allPassed());
        assertTrue(TestingChaosKit.deepDiff(List.of(1, 2), List.of(1, 2)).isEmpty());

        var sql = TestingChaosKit.newSqlQueryCountAsserter();
        sql.record("SELECT 1");
        sql.assertMaxSelects(1);
    }

    @Test
    void batch7TestingSkillsViaFacade() throws Exception {
        try (var spy = TestingChaosKit.attachLogSpy("facade.log.test")) {
            java.util.logging.Logger.getLogger("facade.log.test").info("ready");
            assertTrue(spy.contains(java.util.logging.Level.INFO, "ready"));
        }

        var cap = TestingChaosKit.captureStdStreams(() -> System.out.print("ok"));
        assertEquals("ok", cap.stdout());

        try (var tree = TestingChaosKit.newTempFileTree().file("a.txt", "hi").build("k-")) {
            assertEquals("hi", java.nio.file.Files.readString(tree.resolve("a.txt")));
        }

        assertEquals("v=1", TestingChaosKit.interpolateFixture("v={{x}}", java.util.Map.of("x", 1), true));
        assertTrue(TestingChaosKit.compareGoldenCsv("a,b\n1,2.0", "b,a\n2.001,1", 0.01).equal());
    }

    @Test
    void batch8TestingSkillsViaFacade() throws Exception {
        var cmp = TestingChaosKit.<Integer, Integer>newShadowTrafficComparator(
                x -> x + 1, x -> x + 1, java.util.Objects::equals, Runnable::run);
        assertTrue(cmp.executeAndCompare(5).join().matched());

        assertTrue(TestingChaosKit.evaluatePerfRegressionP95(
                new double[]{10, 11, 12}, new double[]{10, 11, 12.5}, 0.10).passed());

        assertFalse(TestingChaosKit.newThreadLeakDetector().check(() -> {}).hasLeaks());

        var closeSpy = TestingChaosKit.newResourceCloseSpyGuard();
        try (var r = closeSpy.track("r1", () -> {})) {
            assertEquals("r1", r.label());
        }
        assertDoesNotThrow(closeSpy::assertAllClosed);

        var stub = TestingChaosKit.failTimesThenReturn(1, "done");
        assertThrows(IllegalStateException.class, stub::get);
        assertEquals("done", stub.get());
    }

    @Test
    void batch9TestingSkillsThroughFacade() {
        var sim = TestingChaosKit.newCircuitStateSimulator(
                java.time.Clock.systemUTC(), 1, java.time.Duration.ofSeconds(10), 1);
        sim.recordFailure();
        assertEquals(com.msp.test.circuitsim.CircuitStateSimulator.State.OPEN, sim.state());

        assertEquals(3, TestingChaosKit.probeRateLimitBurst(ts -> true, 0L, 3).allowed());
        assertTrue(TestingChaosKit.probeEncodingMojibake(s -> s).allPassed());
        assertTrue(TestingChaosKit.verifySecurityPayloadsBlocked(
                com.msp.test.secpayload.SecurityPayloadCorpus.Category.CRLF,
                s -> s.contains("\n")).allBlocked());
        assertTrue(TestingChaosKit.probeRegexRedos("(a+a+)+b", "a", 25, "!", 2_000L).vulnerable());
    }

    @Test
    void batch10TestingSkillsThroughFacade() throws Exception {
        assertTrue(TestingChaosKit.renderLatencyCdfAscii(new double[]{1, 2, 3}, 10).contains("P050"));
        try (var jwks = TestingChaosKit.startMockJwksServer("{\"keys\":[]}");
             var wh = TestingChaosKit.startMockWebhookReceiver()) {
            assertTrue(jwks.port() > 0);
            assertTrue(wh.requests().isEmpty());
        }
        var g = TestingChaosKit.newTestImpactGraph().addDependency("T1", "A").markTest("T1");
        assertEquals(java.util.Set.of("T1"), g.impactedTests(java.util.Set.of("A")));
        try (var ds = TestingChaosKit.newChaosDiskFullStream(new java.io.ByteArrayOutputStream(), 1)) {
            ds.write(1);
            assertThrows(java.io.IOException.class, () -> ds.write(2));
        }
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
