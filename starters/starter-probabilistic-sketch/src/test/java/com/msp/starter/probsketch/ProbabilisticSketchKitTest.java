package com.msp.starter.probsketch;

import com.msp.prob.blockedbloom.BlockedBloomFilter;
import com.msp.prob.countsketch.CountSketch;
import com.msp.prob.ddsketch.DDSketch;
import com.msp.prob.decaybloom.TimeDecayingBloomFilter;
import com.msp.prob.hdrhistogram.HdrHistogramLite;
import com.msp.prob.kll.KllQuantileSketch;
import com.msp.prob.lossycounting.LossyCounting;
import com.msp.prob.lossycounting.LossyEntry;
import com.msp.prob.misragries.HeavyHitter;
import com.msp.prob.misragries.MisraGriesSummary;
import com.msp.prob.outlier.OutlierReport;
import com.msp.prob.ribbonfilter.RibbonFilter;
import com.msp.prob.spacesaving.SpaceSavingEntry;
import com.msp.prob.spacesaving.SpaceSavingSummary;
import com.msp.prob.vosealias.VoseAliasSampler;
import com.msp.prob.welford.WelfordStats;
import com.msp.prob.wilson.RankedItem;
import com.msp.prob.wilson.VoteEntry;
import com.msp.prob.wilson.WilsonInterval;
import com.msp.prob.wilson.WilsonScoreRanker;
import com.msp.prob.xorfilter.XorFilter;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProbabilisticSketchKitTest {

    @Test
    void heavyHittersFacadeTracksAndMergesShards() {
        MisraGriesSummary<String> nodeA = ProbabilisticSketchKit.heavyHitters(3);
        nodeA.add("GET /checkout", 120);
        nodeA.add("GET /catalog", 60);
        nodeA.add("GET /health", 10);

        MisraGriesSummary<String> nodeB = ProbabilisticSketchKit.heavyHitters(3);
        nodeB.add("GET /checkout", 80);
        nodeB.add("GET /catalog", 90);
        nodeB.add("GET /metrics", 15);

        MisraGriesSummary<String> merged = ProbabilisticSketchKit.mergeHeavyHitters(nodeA, nodeB);
        List<HeavyHitter<String>> top2 = merged.topK(2);

        assertEquals(375L, merged.totalCount());
        assertEquals("GET /checkout", top2.get(0).item());
        assertEquals("GET /catalog", top2.get(1).item());
    }

    @Test
    void onlineStatsFacadeComputesAndMergesTelemetryPartitions() {
        WelfordStats regionUs = ProbabilisticSketchKit.onlineStatsOf(100.0, 105.0, 95.0, 110.0);
        WelfordStats regionEu = ProbabilisticSketchKit.onlineStatsOf(90.0, 100.0, 120.0, 80.0);

        WelfordStats global = ProbabilisticSketchKit.mergeStats(regionUs, regionEu);
        WelfordStats direct = ProbabilisticSketchKit.onlineStatsOf(
                100.0, 105.0, 95.0, 110.0, 90.0, 100.0, 120.0, 80.0);

        assertEquals(8L, global.count());
        assertEquals(100.0, global.mean(), 1e-12);
        assertEquals(direct.sampleVariance(), global.sampleVariance(), 1e-12);
        assertEquals(80.0, global.min(), 1e-12);
        assertEquals(120.0, global.max(), 1e-12);
    }

    @Test
    void outlierFacadeSupportsBothZScoreAndRobustMad() {
        double[] normalWithSpike = {10, 11, 10, 9, 10, 11, 10, 9, 10, 10, 11, 9, 10, 10, 150};
        OutlierReport zReport = ProbabilisticSketchKit.detectOutliersZScore(normalWithSpike);
        assertEquals(1, zReport.outlierCount());
        assertEquals(150.0, zReport.outliers().get(0).value(), 1e-12);

        double[] smallWithExtremeSpike = {10, 11, 12, 10, 11, 9, 5000};
        OutlierReport madReport = ProbabilisticSketchKit.detectOutliersMad(smallWithExtremeSpike);
        assertEquals(1, madReport.outlierCount());
        assertEquals(5000.0, madReport.outliers().get(0).value(), 1e-12);
    }

    @Test
    void wilsonFacadeRanksReviewsWithColdStartProtection() {
        List<VoteEntry<String>> reviews = List.of(
                new VoteEntry<>("review-3-of-3", 3, 0),
                new VoteEntry<>("review-180-of-200", 180, 20),
                new VoteEntry<>("review-45-of-50", 45, 5)
        );

        List<RankedItem<String>> ranked = ProbabilisticSketchKit.rankByWilson95(reviews);
        assertEquals("review-180-of-200", ranked.get(0).item());
        assertEquals("review-45-of-50", ranked.get(1).item());
        assertEquals("review-3-of-3", ranked.get(2).item());

        WilsonInterval ci99 = ProbabilisticSketchKit.wilson99(180, 20);
        assertTrue(ci99.lowerBound() < ranked.get(0).interval().lowerBound());
    }

    @Test
    void weightedSamplerFacadeRoutesTrafficDeterministicallyByWeight() {
        VoseAliasSampler<String> router = ProbabilisticSketchKit.weightedSampler(
                Map.of("v1-stable", 70.0, "v2-canary", 30.0), 2026L);

        int v2Hits = 0;
        int total = 50_000;
        for (int i = 0; i < total; i++) {
            if ("v2-canary".equals(router.sample())) {
                v2Hits++;
            }
        }
        double ratio = (double) v2Hits / total;
        assertEquals(0.30, ratio, 0.01);
    }

    @Test
    void endToEndTelemetryPipelineCombinesAllFiveSkills() {
        // 1. Route traffic with Vose Alias
        VoseAliasSampler<String> endpointSampler = ProbabilisticSketchKit.weightedSampler(
                List.of("/pay", "/search", "/profile"), new double[]{60.0, 30.0, 10.0}, 77L);

        // 2. Track heavy hitters + online latency stats
        MisraGriesSummary<String> hitters = ProbabilisticSketchKit.heavyHitters(3);
        WelfordStats latencyStats = ProbabilisticSketchKit.onlineStats();
        double[] latencyWindow = new double[20];
        for (int i = 0; i < 20; i++) {
            String ep = endpointSampler.sample();
            hitters.add(ep);
            double latency = (i == 19) ? 950.0 : 20.0 + (i % 4);
            latencyWindow[i] = latency;
            latencyStats.add(latency);
        }

        // 3. Detect latency spike via MAD
        OutlierReport anomalies = ProbabilisticSketchKit.detectOutliersMad(latencyWindow);
        assertEquals(1, anomalies.outlierCount());
        assertEquals(950.0, anomalies.outliers().get(0).value(), 1e-12);
        assertEquals(20L, latencyStats.count());
        assertEquals("/pay", hitters.topK(1).get(0).item());

        // 4. Rank endpoint satisfaction via Wilson Score
        WilsonInterval payScore = ProbabilisticSketchKit.wilson(95, 5, WilsonScoreRanker.Z_95);
        assertTrue(payScore.lowerBound() > 0.88);
    }

    @Test
    void xorFilterFacadeBuilds8BitAnd16BitStaticSets() {
        List<String> allowList = new ArrayList<>(500);
        for (int i = 0; i < 500; i++) {
            allowList.add("tenant-" + i);
        }

        XorFilter xor8 = ProbabilisticSketchKit.xorFilter8(allowList);
        XorFilter xor16 = ProbabilisticSketchKit.xorFilter16(allowList);

        assertEquals(500, xor8.itemCount());
        assertEquals(500, xor16.itemCount());
        for (String tenant : allowList) {
            assertTrue(xor8.mightContain(tenant));
            assertTrue(xor16.mightContain(tenant));
        }
        assertFalse(xor16.mightContain("unknown-tenant-99999"));
    }

    @Test
    void ribbonFilterFacadeAchievesCompactMembershipQueries() {
        List<String> blockList = new ArrayList<>(1_000);
        for (int i = 0; i < 1_000; i++) {
            blockList.add("revoked-token-" + i);
        }

        RibbonFilter ribbon = ProbabilisticSketchKit.ribbonFilter(blockList);
        assertEquals(1_000, ribbon.itemCount());
        for (String token : blockList) {
            assertTrue(ribbon.mightContain(token));
        }
        assertTrue(ribbon.bitsPerKey() < 10.0);
    }

    @Test
    void blockedBloomFacadeSupportsCacheLineAlignedInsertAndMerge() {
        BlockedBloomFilter nodeA = ProbabilisticSketchKit.blockedBloomFilterWithBlocks(32, 5);
        BlockedBloomFilter nodeB = ProbabilisticSketchKit.blockedBloomFilterWithBlocks(32, 5);

        nodeA.add("req-101");
        nodeB.add("req-202");

        BlockedBloomFilter union = nodeA.merge(nodeB);
        assertEquals(512, union.blockBits());
        assertEquals(64, union.blockBytes());
        assertTrue(union.mightContain("req-101"));
        assertTrue(union.mightContain("req-202"));
        assertFalse(union.mightContain("req-999"));
    }

    @Test
    void timeDecayingBloomFacadeExpiresStaleItemsWithInjectableClock() {
        final Instant[] now = {Instant.parse("2026-06-01T00:00:00Z")};
        Clock fakeClock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now[0];
            }
        };

        TimeDecayingBloomFilter dedup = ProbabilisticSketchKit.timeDecayingBloomFilter(
                3, Duration.ofSeconds(10), 200, 0.01, fakeClock);

        dedup.add("msg-abc");
        assertTrue(dedup.mightContain("msg-abc"));

        now[0] = now[0].plusSeconds(20);
        assertTrue(dedup.mightContain("msg-abc"));

        now[0] = now[0].plusSeconds(10);
        assertFalse(dedup.mightContain("msg-abc"));
    }

    @Test
    void countSketchFacadeSupportsSignedUpdatesAndLinearMerge() {
        CountSketch shardA = ProbabilisticSketchKit.countSketch(512, 7, 99L);
        CountSketch shardB = ProbabilisticSketchKit.countSketch(512, 7, 99L);

        shardA.add("sku-42", 150);
        shardA.add("sku-42", -30);
        shardB.add("sku-42", 80);
        shardB.add("sku-99", -25);

        CountSketch merged = ProbabilisticSketchKit.mergeCountSketches(shardA, shardB);
        assertEquals(200L, merged.estimate("sku-42"));
        assertEquals(-25L, merged.estimate("sku-99"));
        assertEquals(175L, merged.netDeltaSum());
    }

    @Test
    void spaceSavingFacadeTracksTopKWithErrorBoundsAndMerge() {
        SpaceSavingSummary<String> nodeA = ProbabilisticSketchKit.spaceSaving(5);
        nodeA.add("/api/checkout", 120);
        nodeA.add("/api/search", 50);
        nodeA.add("/api/misc-1", 5);

        SpaceSavingSummary<String> nodeB = ProbabilisticSketchKit.spaceSaving(5);
        nodeB.add("/api/checkout", 80);
        nodeB.add("/api/search", 90);
        nodeB.add("/api/misc-2", 4);

        SpaceSavingSummary<String> merged = ProbabilisticSketchKit.mergeSpaceSaving(nodeA, nodeB);
        List<SpaceSavingEntry<String>> top2 = merged.topK(2);

        assertEquals(349L, merged.totalCount());
        assertEquals("/api/checkout", top2.get(0).item());
        assertEquals(200L, top2.get(0).estimatedCount());
        assertEquals("/api/search", top2.get(1).item());
        assertEquals(140L, top2.get(1).estimatedCount());
    }

    @Test
    void lossyCountingFacadeFindsFrequentItemsWithBucketPruning() {
        LossyCounting<String> detector = ProbabilisticSketchKit.lossyCounting(0.01, 0.10);
        for (int i = 0; i < 1_000; i++) {
            if (i % 4 == 0) {
                detector.add("hot-endpoint");
            } else if (i % 5 == 0) {
                detector.add("warm-endpoint");
            } else {
                detector.add("tail-" + i);
            }
        }

        List<LossyEntry<String>> frequent = detector.frequentItems();
        List<String> keys = frequent.stream().map(LossyEntry::item).toList();
        assertTrue(keys.contains("hot-endpoint"));
        assertTrue(keys.contains("warm-endpoint"));
        assertTrue(detector.pruneCount() >= 10L);
    }

    @Test
    void kllQuantileSketchFacadeEstimatesQuantilesAndMergesShards() {
        KllQuantileSketch a = ProbabilisticSketchKit.kllQuantileSketch(200, 101L);
        KllQuantileSketch b = ProbabilisticSketchKit.kllQuantileSketch(200, 202L);
        for (int i = 1; i <= 5_000; i++) {
            a.update(i);
            b.update(5_000 + i);
        }

        KllQuantileSketch merged = ProbabilisticSketchKit.mergeKllSketches(a, b, 303L);
        assertEquals(10_000L, merged.count());
        assertEquals(5_000.0, merged.quantile(0.5), 250.0);
        assertEquals(9_500.0, merged.quantile(0.95), 250.0);
        assertEquals(0.5, merged.rank(5_000.0), 0.03);
    }

    @Test
    void ddSketchFacadeGuaranteesRelativeLatencyAccuracyAndMerge() {
        DDSketch s1 = ProbabilisticSketchKit.ddSketch(0.01);
        DDSketch s2 = ProbabilisticSketchKit.ddSketch(0.01);
        for (int i = 1; i <= 1_000; i++) {
            s1.accept(i);
            s2.accept(1_000 + i);
        }

        DDSketch merged = ProbabilisticSketchKit.mergeDdSketches(s1, s2);
        assertEquals(2_000L, merged.count());
        assertEquals(1.0, merged.min(), 1e-12);
        assertEquals(2_000.0, merged.max(), 1e-12);
        assertTrue(Math.abs(merged.quantile(0.99) - 1_980.0) / 1_980.0 <= 0.015);
    }

    @Test
    void hdrHistogramFacadeTracksMicrosecondPercentilesAndMerges() {
        HdrHistogramLite shardA = ProbabilisticSketchKit.hdrHistogramMicroseconds(60, 3);
        HdrHistogramLite shardB = ProbabilisticSketchKit.hdrHistogramMicroseconds(60, 3);

        for (long us = 100; us <= 1_000; us += 10) {
            shardA.recordValue(us);
        }
        for (long us = 1_010; us <= 2_000; us += 10) {
            shardB.recordValue(us);
        }

        HdrHistogramLite merged = ProbabilisticSketchKit.mergeHdrHistograms(shardA, shardB);
        assertEquals(shardA.totalCount() + shardB.totalCount(), merged.totalCount());
        assertEquals(100L, merged.minValue());
        assertEquals(2_000L, merged.maxValue());
        assertTrue(merged.p50() >= 1_000L && merged.p50() <= 1_100L);
        assertTrue(merged.p99() >= 1_970L && merged.p99() <= 2_000L);
    }

    @Test
    void batch4ProbabilisticSkillsThroughFacade() {
        var p50 = ProbabilisticSketchKit.p2Quantile(0.5);
        for (int i = 1; i <= 100; i++) p50.add(i);
        assertTrue(p50.estimate() > 30 && p50.estimate() < 70);

        var theta = ProbabilisticSketchKit.thetaSketch(64);
        theta.update("a");
        theta.update("b");
        assertEquals(2.0, theta.estimate(), 1e-9);

        var kmv = ProbabilisticSketchKit.kmvEstimator(64);
        kmv.offer("a");
        assertEquals(1.0, kmv.estimate(), 1e-9);

        var lc = ProbabilisticSketchKit.linearCounting(1024);
        lc.add("x");
        assertTrue(lc.estimate() > 0.5);

        var hll = ProbabilisticSketchKit.hybridHyperLogLog(10);
        hll.add("z");
        assertEquals(1.0, hll.estimate(), 1e-9);
    }

    @Test
    void batch5ProbabilisticSkillsThroughFacade() {
        var rng = new java.util.Random(42L);
        var wr = ProbabilisticSketchKit.<String>weightedReservoir(2, rng);
        wr.offer("a", 1.0);
        wr.offer("b", 5.0);
        assertEquals(2, wr.sample().size());

        var strat = ProbabilisticSketchKit.<String, Integer>stratifiedSampler(2, rng);
        strat.offer("KR", 1);
        assertEquals(1, strat.samplesByStratum().get("KR").size());

        var bp = ProbabilisticSketchKit.bernoulliPoissonSampler(rng);
        assertTrue(bp.sampleBernoulli(1.0));
        assertTrue(bp.samplePoisson(3.0) >= 0);

        var zipf = ProbabilisticSketchKit.zipfianGenerator(10, 1.0, rng);
        assertTrue(zipf.nextIndex() >= 0);

        var pearson = ProbabilisticSketchKit.onlinePearson();
        pearson.add(1, 2);
        pearson.add(2, 4);
        assertEquals(1.0, pearson.pearsonCorrelation(), 1e-9);
    }

    @Test
    void batch6ProbabilisticSkillsThroughFacade() {
        assertEquals(1.0, ProbabilisticSketchKit.spearmanCorrelation(new double[]{1, 2, 3}, new double[]{10, 50, 99}), 1e-9);

        var ewma = ProbabilisticSketchKit.ewmaAnomalyDetector(0.2, 3.0, 3);
        ewma.observe(10); ewma.observe(11); ewma.observe(9); ewma.observe(10);
        assertTrue(ewma.observe(100).anomaly());

        var cusum = ProbabilisticSketchKit.cusumDetector(10.0, 0.5, 5.0);
        cusum.update(13.0); cusum.update(13.0);
        assertTrue(cusum.update(13.0).detected());

        var hw = ProbabilisticSketchKit.holtWintersForecaster(0.3, 0.2, 0.2, 2);
        assertEquals(2, hw.forecast(new double[]{10, 20, 12, 22, 14, 24}, 2).length);

        var ab = ProbabilisticSketchKit.evaluateAbTestChiSquare(100, 1000, 160, 1000, 0.05);
        assertTrue(ab.statisticallySignificant());
    }

    @Test
    void batch7ProbabilisticSkillsThroughFacade() {
        var wt = ProbabilisticSketchKit.evaluateWelchTTest(
                new double[]{10, 11, 10, 9, 10}, new double[]{14, 15, 14, 13, 14}, 0.05);
        assertTrue(wt.statisticallySignificant());

        var bay = ProbabilisticSketchKit.evaluateBayesianAb(50, 500, 85, 500);
        assertTrue(bay.probTreatmentBeatsControl() > 0.98);

        assertTrue(ProbabilisticSketchKit.requiredProportionSampleSize(0.10, 0.02, 0.05, 0.80) > 3000);

        var eg = ProbabilisticSketchKit.epsilonGreedyBandit(List.of("a", "b"), 0.0, new java.util.Random(1));
        eg.recordReward("b", 1.0);
        assertEquals("b", eg.selectArm());

        var ucb = ProbabilisticSketchKit.ucb1Bandit(List.of("a", "b"));
        assertEquals("a", ucb.selectArm());
    }

    @Test
    void batch8ProbabilisticSkillsThroughFacade() {
        var ts = ProbabilisticSketchKit.thompsonSamplingBandit(List.of("a", "b"), new java.util.Random(7));
        ts.recordOutcome("b", true);
        assertNotNull(ts.selectArm());

        var elo = ProbabilisticSketchKit.updateElo(1500, 1500, 1.0, 32.0);
        assertEquals(1516.0, elo.ratingA(), 1e-9);

        var bm25 = ProbabilisticSketchKit.bm25CorpusStats();
        bm25.addDocument(List.of("java", "search"));
        assertTrue(bm25.idf("java") > 0.0);

        assertEquals(0.0, ProbabilisticSketchKit.jsDivergenceBits(new double[]{0.5, 0.5}, new double[]{0.5, 0.5}), 1e-12);
        assertEquals(2.0, ProbabilisticSketchKit.wasserstein1dDistance(new double[]{1, 2}, new double[]{3, 4}), 1e-9);
    }

    @Test
    void batch9ProbabilisticSkillsThroughFacade() {
        var nb = ProbabilisticSketchKit.naiveBayesClassifier(1.0);
        nb.train("pos", List.of("great", "fast"));
        nb.train("neg", List.of("slow", "bug"));
        assertEquals("pos", nb.predict(List.of("fast")));

        var km = ProbabilisticSketchKit.kMeansPlusPlus(
                List.of(new double[]{0, 0}, new double[]{10, 10}), 2, 10, new java.util.Random(1));
        assertEquals(2, km.centroids().length);

        var lsh = ProbabilisticSketchKit.<String>cosineLshIndex(2, 4, 4, new java.util.Random(1));
        lsh.add("a", new double[]{1, 0});
        assertEquals("a", lsh.queryTopK(new double[]{1, 0}, 1).get(0).id());

        var hnsw = ProbabilisticSketchKit.<String>hnswIndex(2, 4, 8, new java.util.Random(1));
        hnsw.insert("p1", new double[]{0, 0});
        assertEquals("p1", hnsw.search(new double[]{0.1, 0.1}, 1).get(0).id());

        var mc = ProbabilisticSketchKit.<String>markovChain();
        mc.observeSequence(List.of("A", "B"));
        assertEquals("B", mc.mostLikelyNext("A").orElseThrow());
    }

    @Test
    void batch10ProbabilisticSkillsThroughFacade() {
        assertEquals(3, ProbabilisticSketchKit.kalmanSmooth1d(new double[]{1, 2, 1.5}, 0.1, 1.0).length);
        assertEquals(2.0, ProbabilisticSketchKit.fitLinearOls(new double[]{1, 2, 3}, new double[]{2, 4, 6}).slope(), 1e-9);
        assertEquals(0.5, ProbabilisticSketchKit.newLogisticRegressionSgd(2, 0.1).predictProbability(new double[]{1, 1}), 1e-9);
        assertEquals(1.0, ProbabilisticSketchKit.shannonEntropyBits(new long[]{5, 5}), 1e-9);
        assertEquals(1, ProbabilisticSketchKit.checkBenfordLaw(List.of(100.0), 15.5).sampleCount());
    }
}
