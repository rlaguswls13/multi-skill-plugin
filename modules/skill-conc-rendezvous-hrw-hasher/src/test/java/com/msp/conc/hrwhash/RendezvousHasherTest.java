package com.msp.conc.hrwhash;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RendezvousHasherTest {

    @Test
    void selectionIsDeterministicAndOrderIndependent() {
        List<WeightedNode> orderA = List.of(
                WeightedNode.of("node-a"), WeightedNode.of("node-b"), WeightedNode.of("node-c"));
        List<WeightedNode> orderB = List.of(
                WeightedNode.of("node-c"), WeightedNode.of("node-a"), WeightedNode.of("node-b"));

        for (int i = 0; i < 200; i++) {
            String key = "session-" + i;
            assertEquals(
                    RendezvousHasher.select(key, orderA),
                    RendezvousHasher.select(key, orderB));
            assertEquals(
                    RendezvousHasher.selectTopN(key, orderA, 3),
                    RendezvousHasher.selectTopN(key, orderB, 3));
        }
    }

    @Test
    void topNReplicasAreDistinctAndConsistentWithPrimarySelection() {
        RendezvousHasher hasher = RendezvousHasher.withNodeIds(
                List.of("cache-1", "cache-2", "cache-3", "cache-4", "cache-5"));

        String primary = hasher.selectNode("order-8821").orElseThrow();
        List<String> top3 = hasher.selectTopN("order-8821", 3);
        List<String> top10 = hasher.selectTopN("order-8821", 10);

        assertEquals(3, top3.size());
        assertEquals(Set.copyOf(top3).size(), 3);
        assertEquals(primary, top3.get(0));
        assertEquals(5, top10.size());
        assertEquals(top3, top10.subList(0, 3));
    }

    @Test
    void removingNodeMovesOnlyKeysPreviouslyAssignedToThatNode() {
        RendezvousHasher hasher = RendezvousHasher.withNodeIds(
                List.of("n1", "n2", "n3", "n4", "n5"));

        Map<String, String> before = new HashMap<>();
        for (int i = 0; i < 2_000; i++) {
            String key = "key-" + i;
            before.put(key, hasher.selectNode(key).orElseThrow());
        }

        assertTrue(hasher.removeNode("n3"));

        int movedFromRemoved = 0;
        for (int i = 0; i < 2_000; i++) {
            String key = "key-" + i;
            String prev = before.get(key);
            String after = hasher.selectNode(key).orElseThrow();
            assertNotEquals("n3", after);
            if ("n3".equals(prev)) {
                movedFromRemoved++;
            } else {
                // Core HRW invariant: keys not on removed node MUST NOT move
                assertEquals(prev, after);
            }
        }
        assertTrue(movedFromRemoved > 0);
    }

    @Test
    void addingNodeMovesKeysOnlyToTheNewNode() {
        RendezvousHasher hasher = RendezvousHasher.withNodeIds(List.of("n1", "n2", "n3", "n4"));

        Map<String, String> before = new HashMap<>();
        for (int i = 0; i < 2_000; i++) {
            String key = "item-" + i;
            before.put(key, hasher.selectNode(key).orElseThrow());
        }

        hasher.addNode("n5");

        int movedToNew = 0;
        for (int i = 0; i < 2_000; i++) {
            String key = "item-" + i;
            String prev = before.get(key);
            String after = hasher.selectNode(key).orElseThrow();
            if (!prev.equals(after)) {
                assertEquals("n5", after);
                movedToNew++;
            }
        }

        double ratio = movedToNew / 2_000.0;
        assertTrue(ratio > 0.14 && ratio < 0.26, "Expected ~0.20 move ratio, got " + ratio);
    }

    @Test
    void weightedNodesReceiveTrafficProportionalToWeight() {
        RendezvousHasher hasher = new RendezvousHasher(List.of(
                WeightedNode.of("small", 1.0),
                WeightedNode.of("large", 3.0)
        ));

        int smallCount = 0;
        int largeCount = 0;
        int total = 20_000;
        for (int i = 0; i < total; i++) {
            String chosen = hasher.selectNode("tenant-key-" + i).orElseThrow();
            if ("small".equals(chosen)) {
                smallCount++;
            } else {
                largeCount++;
            }
        }

        double largeShare = (double) largeCount / total;
        assertTrue(Math.abs(largeShare - 0.75) < 0.03,
                "Expected ~0.75 share for weight=3 vs weight=1, got " + largeShare + " (small=" + smallCount + ")");
    }

    @Test
    void emptyClusterReturnsEmptyResultsAndDynamicUpdatesWork() {
        RendezvousHasher hasher = new RendezvousHasher();
        assertEquals(Optional.empty(), hasher.selectNode("any-key"));
        assertTrue(hasher.selectTopN("any-key", 3).isEmpty());
        assertFalse(hasher.removeNode("missing"));

        hasher.addNode("solo");
        assertEquals(1, hasher.nodeCount());
        assertEquals(Optional.of("solo"), hasher.selectNode("any-key"));
        assertEquals(List.of(), hasher.selectTopN("any-key", 0));
    }

    @Test
    void invalidInputsThrowExceptions() {
        assertThrows(IllegalArgumentException.class, () -> WeightedNode.of(" "));
        assertThrows(IllegalArgumentException.class, () -> WeightedNode.of("n1", 0.0));
        assertThrows(IllegalArgumentException.class, () -> WeightedNode.of("n1", -1.5));
        assertThrows(IllegalArgumentException.class, () -> WeightedNode.of("n1", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> WeightedNode.of("n1", Double.POSITIVE_INFINITY));

        RendezvousHasher hasher = RendezvousHasher.withNodeIds(List.of("n1"));
        assertThrows(NullPointerException.class, () -> hasher.selectNode(null));
        assertThrows(IllegalArgumentException.class, () -> hasher.selectTopN("k", -1));
    }
}
