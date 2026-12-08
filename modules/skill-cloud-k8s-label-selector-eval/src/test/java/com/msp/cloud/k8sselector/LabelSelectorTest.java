package com.msp.cloud.k8sselector;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LabelSelectorTest {

    @Test
    void equalityAndInequalitySelectors() {
        LabelSelector selector = LabelSelector.parse("env=prod, tier!=frontend, app==payments");

        assertTrue(selector.matches(Map.of("env", "prod", "tier", "backend", "app", "payments")));
        // Missing key still satisfies != in Kubernetes semantics
        assertTrue(selector.matches(Map.of("env", "prod", "app", "payments")));
        assertFalse(selector.matches(Map.of("env", "prod", "tier", "frontend", "app", "payments")));
        assertFalse(selector.matches(Map.of("env", "stage", "tier", "backend", "app", "payments")));
    }

    @Test
    void setBasedInNotInExistsAndDoesNotExistSelectors() {
        LabelSelector selector = LabelSelector.parse("env in (prod, stage), app notin (legacy, v1), canary, !deprecated");

        assertTrue(selector.matches(Map.of("env", "prod", "app", "checkout", "canary", "true")));
        assertTrue(selector.matches(Map.of("env", "stage", "canary", "")));
        assertFalse(selector.matches(Map.of("env", "dev", "app", "checkout", "canary", "true")));
        assertFalse(selector.matches(Map.of("env", "prod", "app", "legacy", "canary", "true")));
        assertFalse(selector.matches(Map.of("env", "prod", "app", "checkout"))); // missing canary
        assertFalse(selector.matches(Map.of("env", "prod", "app", "checkout", "canary", "true", "deprecated", "yes")));
    }

    @Test
    void dnsSubdomainPrefixedKeysAndFilteringCollection() {
        LabelSelector selector = LabelSelector.parse("app.kubernetes.io/part-of=commerce, topology.kubernetes.io/zone in (ap-northeast-2a, ap-northeast-2c)");

        record Pod(String name, Map<String, String> labels) {}
        List<Pod> pods = List.of(
                new Pod("pod-1", Map.of("app.kubernetes.io/part-of", "commerce", "topology.kubernetes.io/zone", "ap-northeast-2a")),
                new Pod("pod-2", Map.of("app.kubernetes.io/part-of", "commerce", "topology.kubernetes.io/zone", "ap-northeast-2b")),
                new Pod("pod-3", Map.of("app.kubernetes.io/part-of", "analytics", "topology.kubernetes.io/zone", "ap-northeast-2c"))
        );

        List<Pod> matched = selector.filter(pods, Pod::labels);
        assertEquals(1, matched.size());
        assertEquals("pod-1", matched.get(0).name());
    }

    @Test
    void emptySelectorMatchesEverything() {
        LabelSelector empty = LabelSelector.parse("   ");
        assertTrue(empty.matches(Map.of()));
        assertTrue(empty.matches(Map.of("any", "label")));
        assertEquals("", empty.toSelectorString());
    }

    @Test
    void malformedSelectorsThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> LabelSelector.parse("env in (prod, stage"));
        assertThrows(IllegalArgumentException.class, () -> LabelSelector.parse("env in ()"));
        assertThrows(IllegalArgumentException.class, () -> LabelSelector.parse("env=prod,"));
        assertThrows(IllegalArgumentException.class, () -> LabelSelector.parse("INVALID_PREFIX/key=val"));
        assertThrows(IllegalArgumentException.class, () -> LabelSelector.parse("env=bad value"));
    }
}
