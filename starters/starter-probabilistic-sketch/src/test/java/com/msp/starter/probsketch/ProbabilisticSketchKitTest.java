package com.msp.starter.probsketch;

import com.msp.prob.misragries.HeavyHitter;
import com.msp.prob.misragries.MisraGriesSummary;
import com.msp.prob.outlier.OutlierReport;
import com.msp.prob.vosealias.VoseAliasSampler;
import com.msp.prob.welford.WelfordStats;
import com.msp.prob.wilson.RankedItem;
import com.msp.prob.wilson.VoteEntry;
import com.msp.prob.wilson.WilsonInterval;
import com.msp.prob.wilson.WilsonScoreRanker;
import org.junit.jupiter.api.Test;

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
}
