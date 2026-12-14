package com.msp.sql.deadlock;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaitForGraphDeadlockDetectorTest {

    @Test
    void detectsTwoNodeDeadlockAndSelectsYoungestVictim() {
        var det = new WaitForGraphDeadlockDetector();
        det.registerTransaction("tx1", 1000L);
        det.registerTransaction("tx2", 2000L);
        det.addWaitEdge("tx1", "tx2");
        det.addWaitEdge("tx2", "tx1");

        var cycle = det.detectDeadlock().orElseThrow();
        assertEquals(3, cycle.transactionChain().size());
        assertEquals("tx2", cycle.recommendedVictim());
    }

    @Test
    void detectsThreeNodeCycle() {
        var det = new WaitForGraphDeadlockDetector();
        det.addWaitEdge("T1", "T2");
        det.addWaitEdge("T2", "T3");
        det.addWaitEdge("T3", "T1");

        var cycle = det.detectDeadlock().orElseThrow();
        assertTrue(cycle.transactionChain().contains("T1"));
        assertTrue(cycle.transactionChain().contains("T2"));
        assertTrue(cycle.transactionChain().contains("T3"));
    }

    @Test
    void returnsEmptyForAcyclicWaitGraph() {
        var det = new WaitForGraphDeadlockDetector();
        det.addWaitEdge("T1", "T2");
        det.addWaitEdge("T2", "T3");
        det.addWaitEdge("T1", "T3");

        assertTrue(det.detectDeadlock().isEmpty());
    }

    @Test
    void resolvesDeadlockAfterRemovingVictimTransaction() {
        var det = new WaitForGraphDeadlockDetector();
        det.registerTransaction("tx1", 100L);
        det.registerTransaction("tx2", 200L);
        det.addWaitEdge("tx1", "tx2");
        det.addWaitEdge("tx2", "tx1");

        String victim = det.detectDeadlock().orElseThrow().recommendedVictim();
        det.removeTransaction(victim);
        assertTrue(det.detectDeadlock().isEmpty());
    }

    @Test
    void detectsSelfLoopDeadlock() {
        var det = new WaitForGraphDeadlockDetector();
        det.addWaitEdge("txSelf", "txSelf");
        var cycle = det.detectDeadlock().orElseThrow();
        assertEquals("txSelf", cycle.recommendedVictim());
    }
}
