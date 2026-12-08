# 📐 starter-graph-math

> **Graph, Pathfinding, Optimization & Exact Math Starter Bundle — Dijkstra Shortest Path, Kahn Topological Sort, Tarjan SCC, FFD Bin Packing, and Arbitrary-Precision Exact Rational**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose graph, optimization, and exact numerical modules behind the unified `GraphMathKit` facade.

## Included Modules
- `skill-graph-dijkstra-shortest-path` — Generic weighted directed/undirected Dijkstra shortest-path solver (`shortestPath`, `shortestPathsFrom`, rejecting negative weights)
- `skill-graph-topological-sort-kahn` — Kahn's topological sorter with deterministic lexicographical tie-breaking, parallel dependency level grouping, and exact cycle-member reporting
- `skill-graph-tarjan-scc-detector` — Iterative Tarjan's Strongly Connected Components (SCC) detector identifying circular dependency groups (`findSccs`, `findCyclicComponents`)
- `skill-graph-bin-packing-ffd-solver` — 1D First-Fit Decreasing (FFD) bin-packing solver for container/server capacity allocation with utilization metrics and oversized item rejection
- `skill-math-rational-exact-fraction` — Immutable arbitrary-precision exact `Rational` (`BigInteger`, auto-reduced by GCD, normalized sign, `toBigDecimal`, string parsing)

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
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-graph-dijkstra-shortest-path:jar
.\gradlew.bat :modules:skill-graph-topological-sort-kahn:jar
.\gradlew.bat :modules:skill-graph-tarjan-scc-detector:jar
.\gradlew.bat :modules:skill-graph-bin-packing-ffd-solver:jar
.\gradlew.bat :modules:skill-math-rational-exact-fraction:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
