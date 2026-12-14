package com.msp.graph.louvain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LouvainCommunityDetectorTest {

    @Test
    void separatesTwoWeaklyConnectedCliquesIntoTwoCommunities() {
        var detector = new LouvainCommunityDetector()
                .addEdge("a1", "a2", 5.0).addEdge("a2", "a3", 5.0).addEdge("a1", "a3", 5.0)
                .addEdge("b1", "b2", 5.0).addEdge("b2", "b3", 5.0).addEdge("b1", "b3", 5.0)
                .addEdge("a3", "b1", 0.5); // weak bridge

        var res = detector.detect(20);
        assertEquals(2, res.communityCount());
        assertEquals(res.nodeToCommunity().get("a1"), res.nodeToCommunity().get("a2"));
        assertEquals(res.nodeToCommunity().get("b1"), res.nodeToCommunity().get("b3"));
        assertNotEquals(res.nodeToCommunity().get("a1"), res.nodeToCommunity().get("b1"));
        assertTrue(res.modularity() > 0.3);
    }

    @Test
    void handlesEmptyGraph() {
        var res = new LouvainCommunityDetector().detect(10);
        assertEquals(0, res.communityCount());
        assertEquals(0.0, res.modularity(), 1e-9);
    }

    @Test
    void rejectsNonPositiveWeight() {
        assertThrows(IllegalArgumentException.class, () -> new LouvainCommunityDetector().addEdge("a", "b", 0.0));
    }
}
