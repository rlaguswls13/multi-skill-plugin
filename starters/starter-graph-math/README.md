# 📐 starter-graph-math

> **Graph, Pathfinding, Optimization & Exact Math Starter Bundle — Dijkstra Shortest Path, Kahn Topological Sort, Tarjan SCC, FFD Bin Packing, and Arbitrary-Precision Exact Rational**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose graph, optimization, and exact numerical modules behind the unified `GraphMathKit` facade.

## Included Modules (Batch 1 + Batch 2)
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
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
