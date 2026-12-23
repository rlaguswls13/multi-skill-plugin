# 📐 starter-graph-math

> **Graph, Pathfinding, Flow, Matching, Optimization & Exact Math Starter Bundle — 15 Zero-Dependency Java 21 Modules**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose graph, network flow, bipartite matching, optimization, and exact numerical modules behind the unified `GraphMathKit` facade.

## Included Modules (Batch 1 + Batch 2 + Batch 3)
- `skill-graph-dijkstra-shortest-path` — Generic weighted directed/undirected Dijkstra shortest-path solver (`shortestPath`, `shortestPathsFrom`, rejecting negative weights)
- `skill-graph-topological-sort-kahn` — Kahn's topological sorter with deterministic lexicographical tie-breaking, parallel dependency level grouping, and exact cycle-member reporting
- `skill-graph-tarjan-scc-detector` — Iterative Tarjan's Strongly Connected Components (SCC) detector identifying circular dependency groups (`findSccs`, `findCyclicComponents`)
- `skill-graph-bin-packing-ffd-solver` — 1D First-Fit Decreasing (FFD) bin-packing solver for container/server capacity allocation with utilization metrics and oversized item rejection
- `skill-math-rational-exact-fraction` — Immutable arbitrary-precision exact `Rational` (`BigInteger`, auto-reduced by GCD, normalized sign, `toBigDecimal`, string parsing)
- `skill-graph-astar-heuristic-router` *(Batch 2)* — Generic A* heuristic shortest-path router with pluggable `ToDoubleBiFunction<T, T>` heuristic and 2D grid Manhattan/Euclidean helpers
- `skill-graph-bellman-ford-neg-cycle` *(Batch 2)* — Bellman-Ford shortest-path solver supporting negative edge weights and extracting reachable negative-weight cycles (`hasNegativeCycle`, `negativeCyclePath`)
- `skill-graph-floyd-warshall-all-pairs` *(Batch 2)* — All-pairs shortest-path Floyd-Warshall solver returning distance matrix, `shortestPath(from, to)` reconstruction, and diagonal negative-cycle detection
- `skill-graph-bridge-articulation-point` *(Batch 2)* — Undirected graph Single-Point-of-Failure (SPOF) analyzer finding articulation points (cut vertices) and bridges (cut edges) in `O(V + E)` via iterative Tarjan DFS
- `skill-graph-kruskal-prim-mst` *(Batch 2)* — Minimum Spanning Tree (MST / MSF) solver implementing both Kruskal (Union-Find) and Prim (`PriorityQueue`) algorithms
- `skill-graph-dinic-max-flow-min-cut` *(Batch 3)* — Dinic Maximum Flow & Minimum Cut solver (BFS level graph + current-arc DFS, returns max flow, edge flow assignments, S/T partition, and min-cut edges)
- `skill-graph-min-cost-max-flow` *(Batch 3)* — Minimum-Cost Maximum-Flow (MCMF) logistics & assignment optimizer using Johnson potentials + Dijkstra / SPFA with optional target flow limit
- `skill-graph-hungarian-bipartite-match` *(Batch 3)* — `O(N^3)` Hungarian (Kuhn-Munkres) optimal weighted bipartite assignment supporting rectangular matrices and minimization/maximization modes
- `skill-graph-hopcroft-karp-matching` *(Batch 3)* — `O(E * sqrt(V))` Hopcroft-Karp maximum unweighted bipartite cardinality matching plus Konig's theorem minimum vertex cover helper
- `skill-graph-stable-marriage-gale` *(Batch 3)* — Gale-Shapley proposer-optimal Deferred Acceptance stable matching supporting generic typed participants, unequal sizes, incomplete preference lists, and `isStable(...)` verifier

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-graph-math:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-graph-math:2.0.0'
}
```

## Quick Start (`GraphMathKit`)
```java
import com.msp.graph.binpack.BinPackingResult;
import com.msp.graph.dijkstra.PathResult;
import com.msp.graph.dijkstra.WeightedGraph;
import com.msp.graph.toposort.DirectedGraph;
import com.msp.graph.toposort.TopologicalSortResult;
import com.msp.math.rational.Rational;
import com.msp.starter.graphmath.GraphMathKit;

import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 1. Dijkstra Shortest Path
WeightedGraph<String> network = GraphMathKit.<String>newWeightedGraph()
        .addDirectedEdge("edge-kr", "hub-jp", 32.5)
        .addDirectedEdge("hub-jp", "us-west", 95.0)
        .addDirectedEdge("edge-kr", "us-west", 145.0);
PathResult<String> best = GraphMathKit.shortestPath(network, "edge-kr", "us-west").orElseThrow();
// nodes=[edge-kr, hub-jp, us-west], totalCost=127.5

// 2. Kahn Topological Sort (deterministic order + parallel build waves)
DirectedGraph<String> dag = GraphMathKit.<String>newDirectedGraph()
        .addDependency("app", "service")
        .addDependency("app", "ui")
        .addDependency("service", "core")
        .addDependency("ui", "core");
TopologicalSortResult<String> topo = GraphMathKit.topologicalSort(dag);
// order=[core, service, ui, app], levels=[[core], [service, ui], [app]]

// 3. Tarjan SCC Circular Dependency Detector
List<Set<String>> cycles = GraphMathKit.findCyclicComponents(Map.of(
        "order", List.of("payment"),
        "payment", List.of("order"),
        "audit", List.of()
));
// [[order, payment]]

// 4. 1D FFD Bin Packing
BinPackingResult<String> packed = GraphMathKit.packBins(List.of(
        GraphMathKit.packItem("pod-a", 8.0),
        GraphMathKit.packItem("pod-b", 4.0),
        GraphMathKit.packItem("pod-c", 4.0),
        GraphMathKit.packItem("pod-d", 2.0),
        GraphMathKit.packItem("pod-e", 1.0),
        GraphMathKit.packItem("pod-f", 1.0)
), 10.0);
// binCount=2, overallUtilization=1.0

// 5. Arbitrary-Precision Exact Rational
Rational sum = GraphMathKit.parseRational("1/3").add(GraphMathKit.rational(1, 6)); // 1/2
var decimal = sum.toBigDecimal(4, RoundingMode.HALF_UP); // 0.5000

// 6. A* Heuristic 2D Grid Router (Batch 2)
var grid = GraphMathKit.aStarGrid(5, 5, Set.of(new GridPoint(2, 0), new GridPoint(2, 1)), false);
var aStar = GraphMathKit.aStarGridPath(grid, new GridPoint(0, 0), new GridPoint(4, 0), false).orElseThrow();

// 7. Bellman-Ford Negative Weights & Cycle Detection (Batch 2)
var fx = GraphMathKit.<String>newBellmanFordGraph()
        .addDirectedEdge("USD", "EUR", -0.3)
        .addDirectedEdge("EUR", "KRW", -0.2)
        .addDirectedEdge("KRW", "USD", 0.1);
var bf = GraphMathKit.bellmanFord(fx, "USD"); // bf.hasNegativeCycle() == true

// 8. Floyd-Warshall All-Pairs Shortest Path (Batch 2)
var mesh = GraphMathKit.<String>newFloydWarshallGraph()
        .addDirectedEdge("kr", "jp", 30.0)
        .addDirectedEdge("jp", "us", 90.0)
        .addDirectedEdge("kr", "us", 150.0);
var fw = GraphMathKit.floydWarshall(mesh); // fw.shortestPath("kr", "us") -> [kr, jp, us]

// 9. Bridge & Articulation Point SPOF Analyzer (Batch 2)
var topoNet = GraphMathKit.<String>newUndirectedGraph()
        .addEdge("a", "b").addEdge("b", "c").addEdge("c", "a")
        .addEdge("c", "d");
var spof = GraphMathKit.analyzeSpof(topoNet); // articulationPoints=[c], bridges=[(c -- d)]

// 10. Kruskal & Prim Minimum Spanning Tree (Batch 2)
var sites = GraphMathKit.<String>newMstGraph()
        .addEdge("seoul", "daejeon", 1.5)
        .addEdge("daejeon", "busan", 2.0)
        .addEdge("seoul", "busan", 4.0);
var mst = GraphMathKit.kruskalMst(sites); // totalWeight=3.5, isConnected=true

// 11. Dinic Max-Flow & Min-Cut (Batch 3)
var flowNet = GraphMathKit.<String>newFlowNetwork()
        .addEdge("origin", "edge-a", 15.0)
        .addEdge("origin", "edge-b", 10.0)
        .addEdge("edge-a", "edge-b", 5.0)
        .addEdge("edge-a", "cdn", 8.0)
        .addEdge("edge-b", "cdn", 12.0);
var flow = GraphMathKit.maxFlowMinCut(flowNet, "origin", "cdn"); // maxFlow=20.0, cutCapacity=20.0

// 12. Minimum-Cost Maximum-Flow (Batch 3)
var logistics = GraphMathKit.<String>newMcmfNetwork()
        .addEdge("SRC", "WH1", 10, 0).addEdge("SRC", "WH2", 8, 0)
        .addEdge("WH1", "ST1", 10, 4).addEdge("WH2", "ST2", 8, 2)
        .addEdge("ST1", "SNK", 9, 0).addEdge("ST2", "SNK", 9, 0);
var mcmf = GraphMathKit.minCostMaxFlow(logistics, "SRC", "SNK", 10L); // totalFlow=10, totalCost=24

// 13. Hungarian Optimal Assignment (Batch 3)
var assigned = GraphMathKit.hungarianMinimize(new double[][]{{9, 2, 7}, {6, 4, 3}, {5, 8, 1}});
// totalValue=9.0

// 14. Hopcroft-Karp Maximum Bipartite Matching & Konig Cover (Batch 3)
var bipartite = GraphMathKit.<String, String>newBipartiteGraph()
        .addEdge("dev-1", "task-a").addEdge("dev-2", "task-a").addEdge("dev-2", "task-b");
var hk = GraphMathKit.hopcroftKarpMatching(bipartite); // matchingSize=2, minimumVertexCover.size()=2

// 15. Gale-Shapley Stable Matching (Batch 3)
var stable = GraphMathKit.stableMatching(
        Map.of("Alice", List.of("TeamA", "TeamB"), "Bob", List.of("TeamB", "TeamA")),
        Map.of("TeamA", List.of("Bob", "Alice"), "TeamB", List.of("Alice", "Bob"))
);
boolean valid = GraphMathKit.isStableMatching(
        Map.of("Alice", List.of("TeamA", "TeamB"), "Bob", List.of("TeamB", "TeamA")),
        Map.of("TeamA", List.of("Bob", "Alice"), "TeamB", List.of("Alice", "Bob")),
        stable.proposerToAcceptor()
); // true
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-graph-dijkstra-shortest-path:jar
.\gradlew.bat :modules:skill-graph-topological-sort-kahn:jar
.\gradlew.bat :modules:skill-graph-tarjan-scc-detector:jar
.\gradlew.bat :modules:skill-graph-bin-packing-ffd-solver:jar
.\gradlew.bat :modules:skill-math-rational-exact-fraction:jar
.\gradlew.bat :modules:skill-graph-astar-heuristic-router:jar
.\gradlew.bat :modules:skill-graph-bellman-ford-neg-cycle:jar
.\gradlew.bat :modules:skill-graph-floyd-warshall-all-pairs:jar
.\gradlew.bat :modules:skill-graph-bridge-articulation-point:jar
.\gradlew.bat :modules:skill-graph-kruskal-prim-mst:jar
.\gradlew.bat :modules:skill-graph-dinic-max-flow-min-cut:jar
.\gradlew.bat :modules:skill-graph-min-cost-max-flow:jar
.\gradlew.bat :modules:skill-graph-hungarian-bipartite-match:jar
.\gradlew.bat :modules:skill-graph-hopcroft-karp-matching:jar
.\gradlew.bat :modules:skill-graph-stable-marriage-gale:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-graph-pagerank-power-iteration` | `PageRankSolver` | Power-iteration PageRank with dangling-node redistribution & top-K |
| 17 | `skill-graph-louvain-community-lite` | `LouvainCommunityDetector` | Greedy modularity-optimization community detection (Louvain Phase-1) |
| 18 | `skill-graph-betweenness-centrality` | `BetweennessCentrality` | Brandes' O(VE) exact betweenness centrality for directed/undirected graphs |
| 19 | `skill-graph-lca-binary-lifting` | `BinaryLiftingLca` | O(log N) Lowest Common Ancestor & tree distance solver via binary lifting |
| 20 | `skill-graph-dag-critical-path-cpm` | `CriticalPathMethodSolver` | Project scheduling Critical Path Method (ES/EF/LS/LF, slack, makespan) |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-graph-tsp-2opt-heuristic` | `TspTwoOptSolver` | TSP 최근접 이웃 초기화 + 2-Opt 지역 탐색 휴리스틱 |
| 22 | `skill-graph-knapsack-01-bounded-dp` | `Knapsack01Solver` | 0/1 배낭 문제 DP 솔버 및 선택 아이템 역추적기 |
| 23 | `skill-graph-interval-scheduling-max` | `WeightedIntervalScheduler` | O(N log N) 가중치 최대 구간 스케줄링 최적화기 |
| 24 | `skill-graph-simplex-linear-prog-lite` | `SimplexLpSolverLite` | 표준형 선형 계획법(LP) 단체법(Simplex) 최대화 솔버 |
| 25 | `skill-graph-simulated-annealing-opt` | `SimulatedAnnealingOptimizer` | 범용 모의 담금질(Simulated Annealing) 메타휴리스틱 최적화기 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-graph-genetic-algorithm-lite`: 엘리티즘·토너먼트 선택 제네릭 유전 알고리즘 최적화기 (`GraphMathKit.geneticMaximize()`)
- `skill-graph-constraint-backtrack-csp`: MRV 휴리스틱 기반 제약 충족 문제(CSP) 백트래킹 솔버 (`GraphMathKit.newCspSolver()`)
- `skill-graph-dot-mermaid-exporter`: Graphviz DOT / Mermaid Flowchart 그래프 익스포터 (`GraphMathKit.newGraphExporter()`)
- `skill-math-sparse-matrix-csr-ops`: CSR 희소 행렬 변환·SpMV 곱셈·전치 엔진 (`GraphMathKit.sparseMatrixFromDense()`)
- `skill-math-lu-cholesky-decomposition`: 부분 피벗 LU 선형방정식 해법 및 Cholesky `LL^T` 분해 (`GraphMathKit.solveLinearSystemLu()`, `choleskyDecompose()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-math-qr-eigenvalue-power`: `GraphMathKit.qrDecompose(matrix)` — Householder QR 분해 및 Power Iteration 고유값 계산기
- `skill-math-svd-low-rank-lite`: `GraphMathKit.svdLowRank(matrix, rank, iters)` — 추천/차원축소용 경량 특이값 분해(SVD) 근사기
- `skill-math-fft-cooley-tukey-1d`: `GraphMathKit.fft1d(signal)` — 1차원 고속 푸리에 변환(FFT/IFFT) 신호·주기 분석기
- `skill-math-polynomial-root-newton`: `GraphMathKit.polynomial(coeffs...)` — Horner 다항식 평가·미분·적분 및 Newton-Raphson 근 찾기
- `skill-math-cubic-spline-interpolator`: `GraphMathKit.fitCubicSpline(x, y)` — 자연 3차 스플라인(Cubic Spline) 곡선 보간기

## Batch 8 Expansion (Modules #36–#40)
- `skill-math-numerical-integrator`: `GraphMathKit.integrateSimpson(f, a, b, n)` — Simpson / 5-point Gauss-Legendre / 적응형 수치 적분기
- `skill-math-runge-kutta-rk4-ode`: `GraphMathKit.solveOdeRk4(dydt, t0, y0, tEnd, steps)` — 4차 Runge-Kutta(RK4) 상미분방정식(ODE) 수치 솔버
- `skill-math-bigdecimal-transcendental`: `GraphMathKit.bigDecimalExp(x, mc)` — 임의 정밀도 `BigDecimal` 초월함수(`sqrt`/`exp`/`ln`/`pow`)
- `skill-math-complex-number-algebra`: `GraphMathKit.complex(re, im)` — 불변 복소수 사칙연산·극좌표·오일러 공식 대수 엔진
- `skill-math-quaternion-3d-rotation`: `GraphMathKit.quaternionFromAxisAngle(ax, ay, az, rad)` — 3D 회전·SLERP 보간 쿼터니언 수학 모듈

## Batch 9 Expansion (Modules #41–#45)
- `skill-math-convex-hull-andrew-2d`: `GraphMathKit.convexHull2d(points)` — Andrew's Monotone Chain O(N log N) 2D 볼록 껍질
- `skill-math-polygon-area-centroid`: `GraphMathKit.polygonArea(vertices)` — 단순 다각형 Shoelace 면적·무게중심·내부 판정기
- `skill-math-line-segment-intersection`: `GraphMathKit.segmentIntersection(a, b)` — 2D 선분 교차 여부 및 정확 교점 좌표 솔버
- `skill-math-voronoi-nearest-region-2d`: `GraphMathKit.newVoronoi2d(sites)` — 2D 보로노이 최근접 영역 조회·수직이등분선 유틸
- `skill-math-prime-miller-rabin-sieve`: `GraphMathKit.isPrime64(n)` / `sievePrimesUpTo(limit)` — 에라토스테네스 체 + 64비트 결정론적 Miller-Rabin 소수 판정기

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-math-combinatorics-nck-perm`: `GraphMathKit.newModularCombinatorics(maxN, primeMod)` — 소수 법 모듈러 조합(nCr)/순열(nPr) 엔진
- `skill-math-chinese-remainder-theorem`: `GraphMathKit.solveCrt(remainders, moduli)` — `BigInteger` 중국인의 나머지 정리(CRT) 솔버
- `skill-math-savitzky-golay-smoother`: `GraphMathKit.smoothSavitzkyGolay5(signal)` — 5점/7점 3차 Savitzky-Golay 신호 스무더
- `skill-math-dtw-timeseries-distance`: `GraphMathKit.dtwDistance(a, b)` — Sakoe-Chiba 밴드 지원 시계열 DTW 거리 계산기
- `skill-math-unit-dimensional-analysis`: `GraphMathKit.siQuantity(value, dim)` — SI 차원(M/L/T) 호환성 검사·연산 분석기
