# 📊 starter-probabilistic-sketch

> **Probabilistic Data Structures, Streaming Sketches & Statistics Starter Bundle — 15 Zero-Dependency Java 21 Modules (Heavy Hitters, Quantile Sketches, HDR Latency Histogram, Static/Dynamic Filters & Online Statistics)**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose streaming sketch, quantile estimator, probabilistic filter & statistical modules behind the unified `ProbabilisticSketchKit` facade.

## Included Modules

### Batch 1 — Streaming Sketches & Statistics
- `skill-prob-heavy-hitters-misra-gries` — Streaming Top-K Heavy Hitters Misra-Gries summary (`add`, weighted `add(item, count)`, Agarwal `merge`, `topK`)
- `skill-prob-welford-online-variance` — Numerically stable single-pass Welford online mean, population/sample variance, stdDev, min/max, and Chan's O(1) parallel `merge`
- `skill-prob-zscore-mad-outlier-detector` — Classical Z-Score and robust MAD (`0.6745 * (x - median) / MAD`) outlier detector with configurable threshold and MAD==0 fallback
- `skill-prob-wilson-score-ranker` — Wilson Score lower/upper binomial confidence interval calculator (`Z_90`, `Z_95`, `Z_99`) and review/upvote ranking comparator
- `skill-prob-alias-method-weighted-rng` — O(1) Vose's Alias Method discrete weighted random sampler with O(n) primitive-stack preprocessing and seedable RNG

### Batch 2 — Probabilistic Membership Filters & Signed Sketches
- `skill-prob-xor-filter-static-set` — Static 8-bit/16-bit Xor Filter (`build`, `mightContain`) using 3-hash hypergraph peeling & reverse XOR fingerprint assignment (0% FN, ~0.39% FPR for 8-bit)
- `skill-prob-ribbon-filter-compact` — Compact static membership Ribbon Filter (64-bit banded GF(2) Gaussian elimination + 8-bit fingerprints, ~8.6–9.0 bits/key)
- `skill-prob-bloom-filter-blocked-cache` — Cache-line-aligned (512-bit / 64-byte / 8-long block) Blocked Bloom Filter with single-cache-line lookups and bitwise `merge`
- `skill-prob-bloom-filter-time-decay` — Time-decaying rotating-window Bloom Filter expiring old elements automatically across `N` time buckets with injectable `Clock`
- `skill-prob-count-sketch-signed` — Unbiased Count-Sketch using signed (`+1`/`-1`) hashes and median-of-rows point query estimator, supporting negative updates, linear `merge`, and `innerProduct`

### Batch 3 — Heavy Hitters (Space-Saving / Lossy Counting) & Quantile / Latency Sketches
- `skill-prob-heavy-hitters-space-saving` — Space-Saving (Stream-Summary) accuracy-prioritized Top-K tracker with bounded capacity `k`, per-item `maxError` bound, guaranteed heavy hitter recall, and `merge`
- `skill-prob-heavy-hitters-frequent-lossy` — Manku-Motwani Lossy Counting streaming frequent items detector with error `epsilon`, support threshold `s`, and periodic bucket pruning
- `skill-prob-kll-quantile-sketch` — Karnin-Lang-Liberty (KLL) compactor-hierarchy quantile sketch with theoretical rank-error bounds, `quantile`/`rank`/`cdf`, `merge`, and deterministic seeded RNG
- `skill-prob-ddsketch-relative-quantile` — Datadog DDSketch relative-error-guaranteed quantile sketch with logarithmic index mapping, lowest-collapsing dense store, exact `count/sum/min/max`, and `merge`
- `skill-prob-hdr-histogram-latency-lite` — High Dynamic Range (HDR) microsecond latency histogram with configurable significant digits (1–5), sub-bucket logarithmic bucketing, `p50/p90/p95/p99/p999`, `mean/stdDev`, `merge`, and `reset`

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-probabilistic-sketch:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-probabilistic-sketch:2.0.0'
}
```

## Quick Start (`ProbabilisticSketchKit`)
```java
import com.msp.prob.misragries.HeavyHitter;
import com.msp.prob.misragries.MisraGriesSummary;
import com.msp.prob.outlier.OutlierReport;
import com.msp.prob.vosealias.VoseAliasSampler;
import com.msp.prob.welford.WelfordStats;
import com.msp.prob.wilson.RankedItem;
import com.msp.prob.wilson.VoteEntry;
import com.msp.starter.probsketch.ProbabilisticSketchKit;

import java.util.List;

// 1. Streaming Top-K Heavy Hitters (Misra-Gries)
MisraGriesSummary<String> nodeA = ProbabilisticSketchKit.heavyHitters(5);
nodeA.add("/api/checkout", 120);
nodeA.add("/api/search", 80);
List<HeavyHitter<String>> top = nodeA.topK(2);

// 2. Numerically Stable Online Variance & Parallel Merge (Welford + Chan)
WelfordStats us = ProbabilisticSketchKit.onlineStatsOf(100.0, 105.0, 95.0);
WelfordStats eu = ProbabilisticSketchKit.onlineStatsOf(90.0, 110.0, 100.0);
WelfordStats global = ProbabilisticSketchKit.mergeStats(us, eu);
double stdDev = global.sampleStdDev();

// 3. Z-Score & Robust MAD Outlier Detection
double[] latenciesMs = {10, 11, 12, 10, 11, 9, 980};
OutlierReport anomalies = ProbabilisticSketchKit.detectOutliersMad(latenciesMs, 3.5);
int spikeCount = anomalies.outlierCount(); // 1 (980.0 ms)

// 4. Wilson Score Review / Upvote Ranking (95% Confidence)
List<RankedItem<String>> ranked = ProbabilisticSketchKit.rankByWilson95(List.of(
        new VoteEntry<>("new-2-of-2", 2, 0),
        new VoteEntry<>("proven-95-of-100", 95, 5)
)); // "proven-95-of-100" ranks #1

// 5. O(1) Vose's Alias Method Weighted Random Sampling
VoseAliasSampler<String> canaryRouter = ProbabilisticSketchKit.weightedSampler(
        List.of("v1-stable", "v2-canary", "v3-shadow"),
        new double[]{75.0, 20.0, 5.0},
        42L);
String targetVariant = canaryRouter.sample();

// 6. Static 8-bit / 16-bit Xor Filter (Zero False Negatives)
XorFilter allowList = ProbabilisticSketchKit.xorFilter8(List.of("tenant-a", "tenant-b", "tenant-c"));
boolean allowed = allowList.mightContain("tenant-a"); // true

// 7. Compact GF(2) Ribbon Filter (~8.6 bits/key for 0.39% FPR)
RibbonFilter revokedTokens = ProbabilisticSketchKit.ribbonFilter(List.of("tok-1", "tok-2", "tok-3"));
boolean revoked = revokedTokens.mightContain("tok-2"); // true

// 8. Cache-Line-Aligned (512-bit / 64-byte) Blocked Bloom Filter
BlockedBloomFilter l1Bloom = ProbabilisticSketchKit.blockedBloomFilter(100_000, 0.01);
l1Bloom.add("session-42");
boolean seen = l1Bloom.mightContain("session-42"); // true (single L1 cache line)

// 9. Time-Decaying Rotating-Window Bloom Filter (Injectable Clock)
TimeDecayingBloomFilter recentIps = ProbabilisticSketchKit.timeDecayingBloomFilter(
        6, Duration.ofSeconds(10), 10_000, 0.01, Clock.systemUTC());
recentIps.add("203.0.113.10"); // expires automatically after 60s

// 10. Unbiased Signed Count-Sketch (Negative Updates & Linear Merge)
CountSketch deltaSketch = ProbabilisticSketchKit.countSketch(1024, 7, 42L);
deltaSketch.add("sku-100", 120);
deltaSketch.add("sku-100", -45); // supports decrements/deletions
long netQty = deltaSketch.estimate("sku-100"); // ~75

// 11. Space-Saving (Stream-Summary) Accuracy-Prioritized Top-K
SpaceSavingSummary<String> ss = ProbabilisticSketchKit.spaceSaving(100);
ss.add("/api/checkout", 350);
ss.add("/api/search", 210);
List<SpaceSavingEntry<String>> ssTop = ss.topK(5);

// 12. Manku-Motwani Lossy Counting Frequent Items
LossyCounting<String> lossy = ProbabilisticSketchKit.lossyCounting(0.01, 0.05);
lossy.add("hot-key", 120);
List<LossyEntry<String>> frequent = lossy.frequentItems();

// 13. KLL Quantile Streaming Sketch (Seeded & Mergeable)
KllQuantileSketch kll = ProbabilisticSketchKit.kllQuantileSketch(200, 42L);
kll.updateAll(12.0, 18.5, 25.0, 140.0);
double kllP95 = kll.quantile(0.95);
double kllRank = kll.rank(25.0);

// 14. Datadog DDSketch Relative-Error Latency Quantiles (alpha = 1%)
DDSketch dd = ProbabilisticSketchKit.ddSketch(0.01);
dd.accept(12.4);
dd.accept(980.0);
double ddP99 = dd.quantile(0.99);

// 15. HDR Microsecond Latency Histogram (up to 60s, 3 significant digits)
HdrHistogramLite hdr = ProbabilisticSketchKit.hdrHistogramMicroseconds(60, 3);
hdr.recordValue(1_250L); // 1.25 ms in microseconds
hdr.recordValue(45_000L); // 45 ms
long p99Us = hdr.p99();
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-prob-heavy-hitters-misra-gries:jar
.\gradlew.bat :modules:skill-prob-welford-online-variance:jar
.\gradlew.bat :modules:skill-prob-zscore-mad-outlier-detector:jar
.\gradlew.bat :modules:skill-prob-wilson-score-ranker:jar
.\gradlew.bat :modules:skill-prob-alias-method-weighted-rng:jar
.\gradlew.bat :modules:skill-prob-xor-filter-static-set:jar
.\gradlew.bat :modules:skill-prob-ribbon-filter-compact:jar
.\gradlew.bat :modules:skill-prob-bloom-filter-blocked-cache:jar
.\gradlew.bat :modules:skill-prob-bloom-filter-time-decay:jar
.\gradlew.bat :modules:skill-prob-count-sketch-signed:jar
.\gradlew.bat :modules:skill-prob-heavy-hitters-space-saving:jar
.\gradlew.bat :modules:skill-prob-heavy-hitters-frequent-lossy:jar
.\gradlew.bat :modules:skill-prob-kll-quantile-sketch:jar
.\gradlew.bat :modules:skill-prob-ddsketch-relative-quantile:jar
.\gradlew.bat :modules:skill-prob-hdr-histogram-latency-lite:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-prob-p2-streaming-quantile` (`com.msp.prob.p2quantile`) — Jain & Chlamtac P² O(1)-memory streaming quantile estimator
- `skill-prob-theta-sketch-set-ops` (`com.msp.prob.thetasketch`) — Theta Sketch cardinality estimator with union/intersection/difference
- `skill-prob-kmv-cardinality-estimator` (`com.msp.prob.kmv`) — K-Minimum Values (KMV) mergeable cardinality estimator
- `skill-prob-linear-counting-bitmap` (`com.msp.prob.linearcounting`) — Bitmap-based Linear Counting cardinality sketch
- `skill-prob-hyperloglog-sparse-dense` (`com.msp.prob.hllhybrid`) — Hybrid Sparse-to-Dense 64-bit HyperLogLog estimator


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-prob-weighted-reservoir-a-res` | `WeightedReservoirSampler` | Efraimidis-Spirakis A-Res 가중치 저수지 샘플러 |
| 22 | `skill-prob-stratified-stream-sampler` | `StratifiedStreamSampler` | 계층(Stratum)별 독립 저수지 스트림 샘플러 |
| 23 | `skill-prob-bernoulli-poisson-sampler` | `BernoulliPoissonSampler` | 베르누이/포아송 확률 스트림 샘플러 |
| 24 | `skill-prob-zipfian-distribution-gen` | `ZipfianGenerator` | 멱법칙(Zipfian) 편향 트래픽 분포 생성기 |
| 25 | `skill-prob-online-covariance-pearson` | `OnlinePearsonCovariance` | 단일 패스 온라인 공분산 및 피어슨 상관계수 계산기 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-prob-spearman-rank-correlation`: 평균 순위 타이 처리를 지원하는 스피어만 순위 상관계수 (`ProbabilisticSketchKit.spearmanCorrelation()`)
- `skill-prob-ewma-anomaly-detector`: 지수가중이동평균·분산 기반 실시간 이상치 탐지기 (`ProbabilisticSketchKit.ewmaAnomalyDetector()`)
- `skill-prob-cusum-changepoint-detector`: 양방향 Page CUSUM 평균 이동 변화점 탐지기 (`ProbabilisticSketchKit.cusumDetector()`)
- `skill-prob-holt-winters-forecaster`: Holt-Winters 가법 삼중 지수 평활 시계열 예측기 (`ProbabilisticSketchKit.holtWintersForecaster()`)
- `skill-prob-ab-test-chi-square-eval`: 2x2 분할표 카이제곱 통계량·p-value·리프트 A/B 테스트 평가기 (`ProbabilisticSketchKit.evaluateAbTestChiSquare()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-prob-ab-test-welch-ttest-eval`: `ProbabilisticSketchKit.evaluateWelchTTest(...)` — 연속형 지표 A/B 테스트 Welch t-검정 및 p-value 계산기
- `skill-prob-ab-test-bayesian-beta`: `ProbabilisticSketchKit.evaluateBayesianAb(...)` — 베이지안 Beta-Binomial A/B 승률·기대손실 계산기
- `skill-prob-ab-test-sample-size-calc`: `ProbabilisticSketchKit.requiredProportionSampleSize(...)` — 검정력(Power)·MDE 기반 필요 표본 크기 계산기
- `skill-prob-mab-epsilon-greedy-bandit`: `ProbabilisticSketchKit.epsilonGreedyBandit(...)` — Multi-Armed Bandit Epsilon-Greedy 탐색/활용 엔진
- `skill-prob-mab-ucb1-bandit-selector`: `ProbabilisticSketchKit.ucb1Bandit(...)` — 신뢰상한(UCB1) 기반 동적 트래픽 분배 밴딧


## Batch 8 Expansion (Modules #36–#40)
- `skill-prob-mab-thompson-sampling`: `ProbabilisticSketchKit.thompsonSamplingBandit(...)` — 베이지안 Beta-Bernoulli Thompson Sampling 멀티암드 밴딧
- `skill-prob-elo-glicko-rating-calc`: `ProbabilisticSketchKit.updateElo(...)` — Elo 및 Glicko-1 매칭/랭킹 평점 갱신 계산기
- `skill-prob-bm25-idf-corpus-stats`: `ProbabilisticSketchKit.bm25CorpusStats()` — 온라인 코퍼스 DF/Lucene IDF/평균 문서 길이 통계기
- `skill-prob-kl-js-divergence-calc`: `ProbabilisticSketchKit.jsDivergenceBits(...)` — 이산 확률분포 KL-Divergence 및 Jensen-Shannon 거리 계산기
- `skill-prob-wasserstein-emd-1d-calc`: `ProbabilisticSketchKit.wasserstein1dDistance(...)` — 1차원 Wasserstein-1(Earth Mover's Distance) 계산기

## Batch 9 Expansion (Modules #41–#45)
- `skill-prob-naive-bayes-text-classifier`: `ProbabilisticSketchKit.naiveBayesClassifier(alpha)` — 라플라스 스무딩 다항 나이브 베이즈 경량 텍스트 분류기
- `skill-prob-kmeans-plus-plus-clusterer`: `ProbabilisticSketchKit.kMeansPlusPlus(...)` — K-Means++ 다차원 벡터 경량 클러스터링 엔진
- `skill-prob-cosine-lsh-vector-index`: `ProbabilisticSketchKit.cosineLshIndex(...)` — 랜덤 하이퍼플레인 코사인 LSH 근사 최근접 벡터 검색
- `skill-prob-hnsw-vector-search-lite`: `ProbabilisticSketchKit.hnswIndex(...)` — 순수 Java 경량 HNSW 그래프 근사 벡터 검색 인덱스
- `skill-prob-markov-chain-transition`: `ProbabilisticSketchKit.markovChain()` — 상태 전이 행렬 학습 및 다음 상태 예측 마르코프 체인

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-prob-kalman-filter-1d-smoother`: `ProbabilisticSketchKit.kalmanSmooth1d(...)` — 센서/지표 노이즈 제거 1D 이산 칼만 필터
- `skill-prob-linear-regression-ols`: `ProbabilisticSketchKit.fitLinearOls(x, y)` — 단순 선형 회귀(OLS) 기울기·절편·R² 계산기
- `skill-prob-logistic-regression-sgd`: `ProbabilisticSketchKit.newLogisticRegressionSgd(...)` — 온라인 SGD 이진 분류 로지스틱 회귀 엔진
- `skill-prob-entropy-gini-impurity-calc`: `ProbabilisticSketchKit.shannonEntropyBits(counts)` — 샤넌 엔트로피·지니 불순도·정보 이득(IG) 계산기
- `skill-prob-benford-law-fraud-checker`: `ProbabilisticSketchKit.checkBenfordLaw(...)` — 벤포드 법칙 기반 수치 이상·부정 탐지기
