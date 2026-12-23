package com.msp.test.impactgraph;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestImpactGraphAnalyzerTest {

    @Test
    void findsTransitivelyImpactedTests() {
        var g = new TestImpactGraphAnalyzer()
                .addDependency("ServiceA", "CoreLib")
                .addDependency("ServiceATest", "ServiceA")
                .addDependency("ServiceBTest", "ServiceB")
                .markTest("ServiceATest")
                .markTest("ServiceBTest");
        assertEquals(Set.of("ServiceATest"), g.impactedTests(Set.of("CoreLib")));
    }

    @Test
    void includesDirectlyChangedTestAndHandlesCycles() {
        var g = new TestImpactGraphAnalyzer()
                .addDependency("A", "B")
                .addDependency("B", "A")
                .markTest("A");
        assertEquals(Set.of("A"), g.impactedTests(Set.of("B")));
    }

    @Test
    void returnsEmptyWhenNoTestsImpacted() {
        var g = new TestImpactGraphAnalyzer().markTest("T1");
        assertTrue(g.impactedTests(Set.of("Unrelated")).isEmpty());
    }
}
