package com.msp.msg.rebalance;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConsumerGroupRebalancerTest {

    @Test
    void assignsContiguousRangesInRangeStrategy() {
        var map = ConsumerGroupRebalancer.assign(ConsumerGroupRebalancer.Strategy.RANGE, List.of("c1", "c2"), 5);
        assertEquals(List.of(0, 1, 2), map.get("c1"));
        assertEquals(List.of(3, 4), map.get("c2"));
    }

    @Test
    void assignsAlternatingPartitionsInRoundRobinStrategy() {
        var map = ConsumerGroupRebalancer.assign(ConsumerGroupRebalancer.Strategy.ROUND_ROBIN, List.of("c1", "c2", "c3"), 6);
        assertEquals(List.of(0, 3), map.get("c1"));
        assertEquals(List.of(1, 4), map.get("c2"));
        assertEquals(List.of(2, 5), map.get("c3"));
    }

    @Test
    void stickyRebalanceMinimizesPartitionMovementOnNewMember() {
        Map<String, List<Integer>> prev = ConsumerGroupRebalancer.assign(
                ConsumerGroupRebalancer.Strategy.RANGE, List.of("c1", "c2"), 6);
        Map<String, List<Integer>> next = ConsumerGroupRebalancer.assign(
                ConsumerGroupRebalancer.Strategy.COOPERATIVE_STICKY, List.of("c1", "c2", "c3"), 6, prev);
        assertEquals(2, next.get("c1").size());
        assertEquals(2, next.get("c2").size());
        assertEquals(2, next.get("c3").size());
        assertEquals(2, ConsumerGroupRebalancer.countMovedPartitions(prev, next));
    }

    @Test
    void handlesEmptyMembersAndRejectsZeroPartitions() {
        assertTrue(ConsumerGroupRebalancer.assign(ConsumerGroupRebalancer.Strategy.RANGE, List.of(), 4).isEmpty());
        assertThrows(IllegalArgumentException.class, () ->
                ConsumerGroupRebalancer.assign(ConsumerGroupRebalancer.Strategy.RANGE, List.of("c1"), 0));
    }
}
