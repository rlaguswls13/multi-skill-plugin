# 📊 starter-probabilistic-sketch

> **Probabilistic Data Structures, Streaming Sketches & Statistics Starter Bundle — Misra-Gries Heavy Hitters, Welford Online Variance, Z-Score/MAD Outlier Detection, Wilson Score Ranker, and Vose's Alias Method O(1) Weighted RNG**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose streaming sketch & statistical modules behind the unified `ProbabilisticSketchKit` facade.

## Included Modules
- `skill-prob-heavy-hitters-misra-gries` — Streaming Top-K Heavy Hitters Misra-Gries summary (`add`, weighted `add(item, count)`, Agarwal `merge`, `topK`)
- `skill-prob-welford-online-variance` — Numerically stable single-pass Welford online mean, population/sample variance, stdDev, min/max, and Chan's O(1) parallel `merge`
- `skill-prob-zscore-mad-outlier-detector` — Classical Z-Score and robust MAD (`0.6745 * (x - median) / MAD`) outlier detector with configurable threshold and MAD==0 fallback
- `skill-prob-wilson-score-ranker` — Wilson Score lower/upper binomial confidence interval calculator (`Z_90`, `Z_95`, `Z_99`) and review/upvote ranking comparator
- `skill-prob-alias-method-weighted-rng` — O(1) Vose's Alias Method discrete weighted random sampler with O(n) primitive-stack preprocessing and seedable RNG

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
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-prob-heavy-hitters-misra-gries:jar
.\gradlew.bat :modules:skill-prob-welford-online-variance:jar
.\gradlew.bat :modules:skill-prob-zscore-mad-outlier-detector:jar
.\gradlew.bat :modules:skill-prob-wilson-score-ranker:jar
.\gradlew.bat :modules:skill-prob-alias-method-weighted-rng:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
