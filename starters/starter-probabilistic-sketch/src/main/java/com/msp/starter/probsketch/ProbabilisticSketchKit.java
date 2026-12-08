package com.msp.starter.probsketch;

import com.msp.prob.misragries.MisraGriesSummary;
import com.msp.prob.outlier.OutlierDetector;
import com.msp.prob.outlier.OutlierReport;
import com.msp.prob.vosealias.VoseAliasSampler;
import com.msp.prob.welford.WelfordStats;
import com.msp.prob.wilson.RankedItem;
import com.msp.prob.wilson.VoteEntry;
import com.msp.prob.wilson.WilsonInterval;
import com.msp.prob.wilson.WilsonScoreRanker;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Unified facade for the {@code starter-probabilistic-sketch} domain bundle (Group G06).
 *
 * <p>Aggregates 5 zero-dependency Java 21 probabilistic, streaming sketch, and statistical skills:
 * <ul>
 *   <li>Misra-Gries Top-K Heavy Hitters ({@link MisraGriesSummary})</li>
 *   <li>Welford Online Variance &amp; Chan Parallel Merge ({@link WelfordStats})</li>
 *   <li>Z-Score &amp; Robust MAD Outlier Detection ({@link OutlierDetector})</li>
 *   <li>Wilson Score Confidence Interval &amp; Ranker ({@link WilsonScoreRanker})</li>
 *   <li>Vose's Alias Method O(1) Weighted RNG ({@link VoseAliasSampler})</li>
 * </ul>
 */
public final class ProbabilisticSketchKit {

    private ProbabilisticSketchKit() {
    }

    // -------------------------------------------------------------------------
    // 1. Misra-Gries Top-K Heavy Hitters
    // -------------------------------------------------------------------------

    public static <T> MisraGriesSummary<T> heavyHitters(int maxCounters) {
        return new MisraGriesSummary<>(maxCounters);
    }

    public static <T> MisraGriesSummary<T> mergeHeavyHitters(
            MisraGriesSummary<T> first, MisraGriesSummary<T> second) {
        return MisraGriesSummary.combine(first, second);
    }

    // -------------------------------------------------------------------------
    // 2. Welford Online Variance & Chan Parallel Merge
    // -------------------------------------------------------------------------

    public static WelfordStats onlineStats() {
        return new WelfordStats();
    }

    public static WelfordStats onlineStatsOf(double... values) {
        return WelfordStats.of(values);
    }

    public static WelfordStats mergeStats(WelfordStats first, WelfordStats second) {
        return WelfordStats.combine(first, second);
    }

    // -------------------------------------------------------------------------
    // 3. Z-Score & Robust MAD Outlier Detector
    // -------------------------------------------------------------------------

    public static OutlierReport detectOutliersZScore(double[] values) {
        return OutlierDetector.detectByZScore(values);
    }

    public static OutlierReport detectOutliersZScore(double[] values, double threshold) {
        return OutlierDetector.detectByZScore(values, threshold);
    }

    public static OutlierReport detectOutliersMad(double[] values) {
        return OutlierDetector.detectByMad(values);
    }

    public static OutlierReport detectOutliersMad(double[] values, double threshold) {
        return OutlierDetector.detectByMad(values, threshold);
    }

    // -------------------------------------------------------------------------
    // 4. Wilson Score Confidence Interval & Ranker
    // -------------------------------------------------------------------------

    public static WilsonInterval wilson95(long positives, long negatives) {
        return WilsonScoreRanker.interval95(positives, negatives);
    }

    public static WilsonInterval wilson99(long positives, long negatives) {
        return WilsonScoreRanker.interval99(positives, negatives);
    }

    public static WilsonInterval wilson(long positives, long negatives, double zScore) {
        return WilsonScoreRanker.interval(positives, negatives, zScore);
    }

    public static <T> List<RankedItem<T>> rankByWilson(List<VoteEntry<T>> entries, double zScore) {
        return WilsonScoreRanker.rank(entries, zScore);
    }

    public static <T> List<RankedItem<T>> rankByWilson95(List<VoteEntry<T>> entries) {
        return WilsonScoreRanker.rank(entries, WilsonScoreRanker.Z_95);
    }

    // -------------------------------------------------------------------------
    // 5. Vose's Alias Method O(1) Weighted RNG
    // -------------------------------------------------------------------------

    public static <T> VoseAliasSampler<T> weightedSampler(List<T> items, double[] weights) {
        return VoseAliasSampler.of(items, weights);
    }

    public static <T> VoseAliasSampler<T> weightedSampler(List<T> items, double[] weights, long seed) {
        return VoseAliasSampler.of(items, weights, seed);
    }

    public static <T> VoseAliasSampler<T> weightedSampler(List<T> items, double[] weights, RandomGenerator random) {
        return VoseAliasSampler.of(items, weights, random);
    }

    public static <T> VoseAliasSampler<T> weightedSampler(Map<T, Double> weightedItems, long seed) {
        return VoseAliasSampler.fromMap(weightedItems, seed);
    }
}
