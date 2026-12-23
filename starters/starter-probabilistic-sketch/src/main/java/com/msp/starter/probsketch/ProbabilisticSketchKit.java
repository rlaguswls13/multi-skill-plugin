package com.msp.starter.probsketch;

import com.msp.prob.blockedbloom.BlockedBloomFilter;
import com.msp.prob.countsketch.CountSketch;
import com.msp.prob.ddsketch.DDSketch;
import com.msp.prob.decaybloom.TimeDecayingBloomFilter;
import com.msp.prob.hdrhistogram.HdrHistogramLite;
import com.msp.prob.kll.KllQuantileSketch;
import com.msp.prob.lossycounting.LossyCounting;
import com.msp.prob.misragries.MisraGriesSummary;
import com.msp.prob.outlier.OutlierDetector;
import com.msp.prob.outlier.OutlierReport;
import com.msp.prob.ribbonfilter.RibbonFilter;
import com.msp.prob.spacesaving.SpaceSavingSummary;
import com.msp.prob.vosealias.VoseAliasSampler;
import com.msp.prob.welford.WelfordStats;
import com.msp.prob.wilson.RankedItem;
import com.msp.prob.wilson.VoteEntry;
import com.msp.prob.wilson.WilsonInterval;
import com.msp.prob.wilson.WilsonScoreRanker;
import com.msp.prob.xorfilter.XorFilter;

import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Unified facade for the {@code starter-probabilistic-sketch} domain bundle (Group G06).
 *
 * <p>Aggregates 15 zero-dependency Java 21 probabilistic, streaming sketch, and statistical skills:
 * <ul>
 *   <li>Misra-Gries Top-K Heavy Hitters ({@link MisraGriesSummary})</li>
 *   <li>Welford Online Variance &amp; Chan Parallel Merge ({@link WelfordStats})</li>
 *   <li>Z-Score &amp; Robust MAD Outlier Detection ({@link OutlierDetector})</li>
 *   <li>Wilson Score Confidence Interval &amp; Ranker ({@link WilsonScoreRanker})</li>
 *   <li>Vose's Alias Method O(1) Weighted RNG ({@link VoseAliasSampler})</li>
 *   <li>Static 8-bit/16-bit Xor Filter ({@link XorFilter})</li>
 *   <li>Compact GF(2) Ribbon Filter ({@link RibbonFilter})</li>
 *   <li>Cache-Line-Aligned Blocked Bloom Filter ({@link BlockedBloomFilter})</li>
 *   <li>Time-Decaying Rotating-Window Bloom Filter ({@link TimeDecayingBloomFilter})</li>
 *   <li>Unbiased Signed Count-Sketch ({@link CountSketch})</li>
 *   <li>Space-Saving Accuracy-Prioritized Top-K ({@link SpaceSavingSummary})</li>
 *   <li>Manku-Motwani Lossy Counting Frequent Items ({@link LossyCounting})</li>
 *   <li>Karnin-Lang-Liberty KLL Quantile Sketch ({@link KllQuantileSketch})</li>
 *   <li>Datadog DDSketch Relative-Error Quantiles ({@link DDSketch})</li>
 *   <li>HDR Microsecond Latency Histogram ({@link HdrHistogramLite})</li>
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

    // -------------------------------------------------------------------------
    // 6. Static 8-bit / 16-bit Xor Filter
    // -------------------------------------------------------------------------

    public static XorFilter xorFilter(Collection<String> keys) {
        return XorFilter.build(keys);
    }

    public static XorFilter xorFilter8(Collection<String> keys) {
        return XorFilter.build8(keys);
    }

    public static XorFilter xorFilter16(Collection<String> keys) {
        return XorFilter.build16(keys);
    }

    // -------------------------------------------------------------------------
    // 7. Compact GF(2) Ribbon Filter
    // -------------------------------------------------------------------------

    public static RibbonFilter ribbonFilter(Collection<String> keys) {
        return RibbonFilter.build(keys);
    }

    public static RibbonFilter ribbonFilter(Collection<String> keys, double overheadFactor) {
        return RibbonFilter.build(keys, overheadFactor);
    }

    // -------------------------------------------------------------------------
    // 8. Cache-Line-Aligned Blocked Bloom Filter
    // -------------------------------------------------------------------------

    public static BlockedBloomFilter blockedBloomFilter(long expectedInsertions, double falsePositiveRate) {
        return BlockedBloomFilter.create(expectedInsertions, falsePositiveRate);
    }

    public static BlockedBloomFilter blockedBloomFilterWithBlocks(int blockCount, int hashFunctions) {
        return BlockedBloomFilter.withBlocks(blockCount, hashFunctions);
    }

    // -------------------------------------------------------------------------
    // 9. Time-Decaying Rotating-Window Bloom Filter
    // -------------------------------------------------------------------------

    public static TimeDecayingBloomFilter timeDecayingBloomFilter(
            int bucketCount, Duration bucketDuration, long expectedInsertionsPerBucket, double falsePositiveRate) {
        return TimeDecayingBloomFilter.create(
                bucketCount, bucketDuration, expectedInsertionsPerBucket, falsePositiveRate);
    }

    public static TimeDecayingBloomFilter timeDecayingBloomFilter(
            int bucketCount,
            Duration bucketDuration,
            long expectedInsertionsPerBucket,
            double falsePositiveRate,
            Clock clock) {
        return TimeDecayingBloomFilter.create(
                bucketCount, bucketDuration, expectedInsertionsPerBucket, falsePositiveRate, clock);
    }

    // -------------------------------------------------------------------------
    // 10. Unbiased Signed Count-Sketch
    // -------------------------------------------------------------------------

    public static CountSketch countSketch(int width, int depth) {
        return CountSketch.create(width, depth);
    }

    public static CountSketch countSketch(int width, int depth, long seed) {
        return CountSketch.create(width, depth, seed);
    }

    public static CountSketch countSketchWithAccuracy(double epsilon, double delta) {
        return CountSketch.withAccuracy(epsilon, delta);
    }

    public static CountSketch mergeCountSketches(CountSketch first, CountSketch second) {
        return first.merge(second);
    }

    // -------------------------------------------------------------------------
    // 11. Space-Saving (Stream-Summary) Accuracy-Prioritized Top-K
    // -------------------------------------------------------------------------

    public static <T> SpaceSavingSummary<T> spaceSaving(int capacity) {
        return SpaceSavingSummary.create(capacity);
    }

    public static <T> SpaceSavingSummary<T> mergeSpaceSaving(
            SpaceSavingSummary<T> first, SpaceSavingSummary<T> second) {
        return SpaceSavingSummary.combine(first, second);
    }

    // -------------------------------------------------------------------------
    // 12. Manku-Motwani Lossy Counting Frequent Items
    // -------------------------------------------------------------------------

    public static <T> LossyCounting<T> lossyCounting(double epsilon, double supportThreshold) {
        return LossyCounting.create(epsilon, supportThreshold);
    }

    // -------------------------------------------------------------------------
    // 13. Karnin-Lang-Liberty (KLL) Quantile Sketch
    // -------------------------------------------------------------------------

    public static KllQuantileSketch kllQuantileSketch() {
        return KllQuantileSketch.create();
    }

    public static KllQuantileSketch kllQuantileSketch(int k) {
        return KllQuantileSketch.create(k);
    }

    public static KllQuantileSketch kllQuantileSketch(int k, long seed) {
        return KllQuantileSketch.create(k, seed);
    }

    public static KllQuantileSketch mergeKllSketches(
            KllQuantileSketch first, KllQuantileSketch second, long seed) {
        return KllQuantileSketch.combine(first, second, seed);
    }

    // -------------------------------------------------------------------------
    // 14. Datadog DDSketch Relative-Error Quantile Sketch
    // -------------------------------------------------------------------------

    public static DDSketch ddSketch(double relativeAccuracy) {
        return DDSketch.create(relativeAccuracy);
    }

    public static DDSketch ddSketch(double relativeAccuracy, int maxBins) {
        return DDSketch.create(relativeAccuracy, maxBins);
    }

    public static DDSketch mergeDdSketches(DDSketch first, DDSketch second) {
        return DDSketch.combine(first, second);
    }

    // -------------------------------------------------------------------------
    // 15. HDR Microsecond Latency Histogram
    // -------------------------------------------------------------------------

    public static HdrHistogramLite hdrHistogram(long highestTrackableValue, int significantDigits) {
        return HdrHistogramLite.create(highestTrackableValue, significantDigits);
    }

    public static HdrHistogramLite hdrHistogramMicroseconds(long maxSeconds, int significantDigits) {
        return HdrHistogramLite.microseconds(maxSeconds, significantDigits);
    }

    public static HdrHistogramLite mergeHdrHistograms(HdrHistogramLite first, HdrHistogramLite second) {
        return HdrHistogramLite.combine(first, second);
    }

    // -------------------------------------------------------------------------
    // 16. P2 O(1)-Memory Streaming Quantile (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.prob.p2quantile.P2QuantileEstimator p2Quantile(double quantile) {
        return new com.msp.prob.p2quantile.P2QuantileEstimator(quantile);
    }

    // -------------------------------------------------------------------------
    // 17. Theta Sketch Set Operations (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.prob.thetasketch.ThetaSketch thetaSketch(int k) {
        return new com.msp.prob.thetasketch.ThetaSketch(k);
    }

    // -------------------------------------------------------------------------
    // 18. KMV Cardinality Estimator (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.prob.kmv.KmvCardinalityEstimator kmvEstimator(int k) {
        return new com.msp.prob.kmv.KmvCardinalityEstimator(k);
    }

    // -------------------------------------------------------------------------
    // 19. Linear Counting Bitmap (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.prob.linearcounting.LinearCountingSketch linearCounting(int bitSize) {
        return new com.msp.prob.linearcounting.LinearCountingSketch(bitSize);
    }

    // -------------------------------------------------------------------------
    // 20. Hybrid Sparse-to-Dense HyperLogLog (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.prob.hllhybrid.HybridHyperLogLog hybridHyperLogLog(int precision) {
        return new com.msp.prob.hllhybrid.HybridHyperLogLog(precision);
    }

    // -------------------------------------------------------------------------
    // 21. Weighted Reservoir A-Res Sampler (Batch 5)
    // -------------------------------------------------------------------------

    public static <T> com.msp.prob.wreservoir.WeightedReservoirSampler<T> weightedReservoir(int capacity, java.util.Random rng) {
        return new com.msp.prob.wreservoir.WeightedReservoirSampler<>(capacity, rng);
    }

    // -------------------------------------------------------------------------
    // 22. Stratified Stream Sampler (Batch 5)
    // -------------------------------------------------------------------------

    public static <K, V> com.msp.prob.stratified.StratifiedStreamSampler<K, V> stratifiedSampler(int perStratumCap, java.util.Random rng) {
        return new com.msp.prob.stratified.StratifiedStreamSampler<>(perStratumCap, rng);
    }

    // -------------------------------------------------------------------------
    // 23. Bernoulli & Poisson Sampler (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.prob.bernoulli.BernoulliPoissonSampler bernoulliPoissonSampler(java.util.Random rng) {
        return new com.msp.prob.bernoulli.BernoulliPoissonSampler(rng);
    }

    // -------------------------------------------------------------------------
    // 24. Zipfian Power-Law Generator (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.prob.zipf.ZipfianGenerator zipfianGenerator(int itemCount, double exponent, java.util.Random rng) {
        return new com.msp.prob.zipf.ZipfianGenerator(itemCount, exponent, rng);
    }

    // -------------------------------------------------------------------------
    // 25. Online Covariance & Pearson Correlation (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.prob.pearson.OnlinePearsonCovariance onlinePearson() {
        return new com.msp.prob.pearson.OnlinePearsonCovariance();
    }

    // -------------------------------------------------------------------------
    // 26. Spearman Rank Correlation (Batch 6)
    // -------------------------------------------------------------------------

    public static double spearmanCorrelation(double[] x, double[] y) {
        return com.msp.prob.spearman.SpearmanRankCorrelation.correlation(x, y);
    }

    // -------------------------------------------------------------------------
    // 27. EWMA Streaming Anomaly Detector (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.prob.ewma.EwmaAnomalyDetector ewmaAnomalyDetector(
            double alpha, double zThreshold, int warmupCount) {
        return new com.msp.prob.ewma.EwmaAnomalyDetector(alpha, zThreshold, warmupCount);
    }

    // -------------------------------------------------------------------------
    // 28. Two-Sided CUSUM Changepoint Detector (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.prob.cusum.CusumChangepointDetector cusumDetector(
            double targetMean, double slackK, double thresholdH) {
        return new com.msp.prob.cusum.CusumChangepointDetector(targetMean, slackK, thresholdH);
    }

    // -------------------------------------------------------------------------
    // 29. Holt-Winters Forecaster (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.prob.holtwinters.HoltWintersForecaster holtWintersForecaster(
            double alpha, double beta, double gamma, int seasonLength) {
        return new com.msp.prob.holtwinters.HoltWintersForecaster(alpha, beta, gamma, seasonLength);
    }

    // -------------------------------------------------------------------------
    // 30. A/B Test Chi-Square Evaluator (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.prob.chisquare.AbTestChiSquareEvaluator.EvaluationResult evaluateAbTestChiSquare(
            long controlConv, long controlTrials, long treatmentConv, long treatmentTrials, double alpha) {
        return com.msp.prob.chisquare.AbTestChiSquareEvaluator.evaluate(
                controlConv, controlTrials, treatmentConv, treatmentTrials, alpha);
    }

    // -------------------------------------------------------------------------
    // 31. Welch t-Test Evaluator (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.prob.welch.WelchTTestEvaluator.TTestResult evaluateWelchTTest(
            double[] sampleA, double[] sampleB, double alpha) {
        return com.msp.prob.welch.WelchTTestEvaluator.evaluate(sampleA, sampleB, alpha);
    }

    // -------------------------------------------------------------------------
    // 32. Bayesian Beta-Binomial A/B Evaluator (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.prob.bayesianab.BayesianBetaAbEvaluator.BayesianResult evaluateBayesianAb(
            long controlSuccess, long controlTrials, long treatmentSuccess, long treatmentTrials) {
        return com.msp.prob.bayesianab.BayesianBetaAbEvaluator.evaluate(
                controlSuccess, controlTrials, treatmentSuccess, treatmentTrials);
    }

    // -------------------------------------------------------------------------
    // 33. A/B Test Sample Size Calculator (Batch 7)
    // -------------------------------------------------------------------------

    public static long requiredProportionSampleSize(double baselineRate, double mde, double alpha, double power) {
        return com.msp.prob.samplesize.AbTestSampleSizeCalculator.forProportions(baselineRate, mde, alpha, power);
    }

    // -------------------------------------------------------------------------
    // 34. Epsilon-Greedy Bandit (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.prob.epsgreedy.EpsilonGreedyBandit epsilonGreedyBandit(
            List<String> arms, double epsilon, java.util.Random random) {
        return new com.msp.prob.epsgreedy.EpsilonGreedyBandit(arms, epsilon, random);
    }

    // -------------------------------------------------------------------------
    // 35. UCB1 Bandit Selector (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.prob.ucb1.Ucb1BanditSelector ucb1Bandit(List<String> arms) {
        return new com.msp.prob.ucb1.Ucb1BanditSelector(arms);
    }

    // -------------------------------------------------------------------------
    // 36–40. Batch 8 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.prob.thompson.ThompsonSamplingBandit thompsonSamplingBandit(
            List<String> arms, java.util.Random random) {
        return new com.msp.prob.thompson.ThompsonSamplingBandit(arms, random);
    }

    public static com.msp.prob.eloglicko.EloGlickoRatingCalc.EloPair updateElo(
            double ratingA, double ratingB, double scoreA, double kFactor) {
        return com.msp.prob.eloglicko.EloGlickoRatingCalc.updateElo(ratingA, ratingB, scoreA, kFactor);
    }

    public static com.msp.prob.bm25stats.Bm25CorpusStats bm25CorpusStats() {
        return new com.msp.prob.bm25stats.Bm25CorpusStats();
    }

    public static double jsDivergenceBits(double[] p, double[] q) {
        return com.msp.prob.divergence.KlJsDivergenceCalc.jsDivergenceBits(p, q);
    }

    public static double wasserstein1dDistance(double[] u, double[] v) {
        return com.msp.prob.wasserstein.Wasserstein1dDistanceCalc.distance(u, v);
    }

    // -------------------------------------------------------------------------
    // 41–45. Batch 9 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.prob.naivebayes.MultinomialNaiveBayesClassifier naiveBayesClassifier(double laplaceAlpha) {
        return new com.msp.prob.naivebayes.MultinomialNaiveBayesClassifier(laplaceAlpha);
    }

    public static com.msp.prob.kmeans.KMeansPlusPlusClusterer.ClusterResult kMeansPlusPlus(
            List<double[]> points, int k, int maxIterations, java.util.Random random) {
        return com.msp.prob.kmeans.KMeansPlusPlusClusterer.fit(points, k, maxIterations, random);
    }

    public static <T> com.msp.prob.cosinelsh.CosineLshVectorIndex<T> cosineLshIndex(
            int dimensions, int hashBits, int numTables, java.util.Random random) {
        return new com.msp.prob.cosinelsh.CosineLshVectorIndex<>(dimensions, hashBits, numTables, random);
    }

    public static <T> com.msp.prob.hnsw.HnswVectorSearchLite<T> hnswIndex(
            int dimensions, int maxNeighbors, int efSearch, java.util.Random random) {
        return new com.msp.prob.hnsw.HnswVectorSearchLite<>(dimensions, maxNeighbors, efSearch, random);
    }

    public static <S> com.msp.prob.markov.MarkovChainTransitionModel<S> markovChain() {
        return new com.msp.prob.markov.MarkovChainTransitionModel<>();
    }

    // -------------------------------------------------------------------------
    // 46–50. Batch 10 Expansion (Final — 50 Modules Complete)
    // -------------------------------------------------------------------------

    public static double[] kalmanSmooth1d(double[] measurements, double q, double r) {
        return com.msp.prob.kalman1d.KalmanFilter1DSmoother.smoothSeries(measurements, q, r);
    }

    public static com.msp.prob.olsreg.LinearRegressionOls.RegressionModel fitLinearOls(double[] x, double[] y) {
        return com.msp.prob.olsreg.LinearRegressionOls.fit(x, y);
    }

    public static com.msp.prob.logreg.LogisticRegressionSgd newLogisticRegressionSgd(int features, double lr) {
        return new com.msp.prob.logreg.LogisticRegressionSgd(features, lr);
    }

    public static double shannonEntropyBits(long[] counts) {
        return com.msp.prob.infotheory.EntropyGiniCalculator.shannonEntropyBits(counts);
    }

    public static com.msp.prob.benford.BenfordLawFraudChecker.BenfordReport checkBenfordLaw(
            List<Double> values, double chiSquareThreshold) {
        return com.msp.prob.benford.BenfordLawFraudChecker.evaluate(values, chiSquareThreshold);
    }
}
