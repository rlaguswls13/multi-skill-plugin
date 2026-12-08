# 🧪 starter-testing-chaos

> **Testing, Chaos & QA Engineering Starter Bundle — Time-Travel Clock, Soft Assertions, Pairwise Combinatorial Generator, Chaos Exception Monkey, and Ephemeral Port Allocator**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose testing, QA, and chaos engineering modules behind the unified `TestingChaosKit` facade.

## Included Modules
- `skill-test-clock-time-travel-driver` — Thread-safe controllable `TimeTravelClock extends java.time.Clock` (`advanceBy`, `rewindBy`, `setInstant`, `tick`, `reset`)
- `skill-test-soft-assertion-collector` — Multi-failure `SoftAssertions` collector aggregating all failures into a single `MultipleAssertionError` on `assertAll()`
- `skill-test-pairwise-combinatorial` — Deterministic All-Pairs (2-Way) IPO combinatorial test case generator guaranteeing 100% pair coverage
- `skill-test-chaos-exception-monkey` — Seedable & scheduled `ChaosMonkey` fault/latency injector with `ChaosStats` telemetry
- `skill-test-port-ephemeral-allocator` — Collision-free local loopback TCP & UDP ephemeral port allocator and availability checker

## Gradle Dependency
```groovy
dependencies {
    testImplementation 'com.msp:starter-testing-chaos:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    testImplementation 'com.github.rlaguswls13.multi-skill-plugin:starter-testing-chaos:2.0.0'
}
```

## Quick Start (`TestingChaosKit`)
```java
import com.msp.starter.testingchaos.TestingChaosKit;
import com.msp.test.chaosmonkey.ChaosMonkey;
import com.msp.test.clockdriver.TimeTravelClock;
import com.msp.test.pairwise.ParameterFactor;
import com.msp.test.pairwise.TestCase;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

// 1. Deterministic Time-Travel Clock
TimeTravelClock clock = TestingChaosKit.timeTravelClock(Instant.parse("2026-07-01T00:00:00Z"));
clock.advanceBy(Duration.ofMinutes(15));
clock.rewindBy(Duration.ofMinutes(5));

// 2. Soft Assertions (Collect all failures before failing)
TestingChaosKit.assertSoftly(softly -> {
    softly.assertEquals(200, response.status(), "HTTP status");
    softly.assertNotNull(response.body(), "body");
    softly.assertTrue(response.latencyMs() < 100, "latency budget");
});

// 3. Pairwise (2-Way) Combinatorial Test Matrix
List<TestCase> matrix = TestingChaosKit.pairwise(List.of(
        ParameterFactor.of("os", "Linux", "macOS", "Windows"),
        ParameterFactor.of("browser", "Chrome", "Firefox", "Safari"),
        ParameterFactor.of("auth", "JWT", "OAuth2")
));

// 4. Deterministic Chaos Monkey Fault Injection
ChaosMonkey monkey = TestingChaosKit.chaosMonkey()
        .seed(42L)
        .failureRate(0.25)
        .failOnCalls(1, 5)
        .fixedLatency(Duration.ofMillis(10))
        .build();
String payload = monkey.execute(() -> fetchUpstream());

// 5. Collision-Free Ephemeral Port Allocation
List<Integer> ports = TestingChaosKit.allocateTcpPorts(3);
boolean free = TestingChaosKit.isPortAvailable(ports.get(0));
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-test-clock-time-travel-driver:jar
.\gradlew.bat :modules:skill-test-soft-assertion-collector:jar
.\gradlew.bat :modules:skill-test-pairwise-combinatorial:jar
.\gradlew.bat :modules:skill-test-chaos-exception-monkey:jar
.\gradlew.bat :modules:skill-test-port-ephemeral-allocator:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
