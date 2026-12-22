package com.msp.sql.hashshard;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HashShardConsistentMapperTest {

    @Test
    void routesDeterministicallyAndBalances1024ShardsEvenly() {
        var mapper = new HashShardConsistentMapper(List.of("db-0", "db-1", "db-2", "db-3"));
        var r1 = mapper.route("tenant:42");
        var r2 = mapper.route("tenant:42");
        assertEquals(r1, r2);
        assertTrue(r1.logicalShard() >= 0 && r1.logicalShard() < 1024);

        var dist = mapper.nodeDistribution();
        assertEquals(256, dist.get("db-0"));
        assertEquals(256, dist.get("db-3"));
    }

    @Test
    void plansShardMigrationWhenScalingOutNodes() {
        var mapper = new HashShardConsistentMapper(16, List.of("db-0", "db-1"));
        var migrations = mapper.planRebalance(List.of("db-0", "db-1", "db-2", "db-3"));
        assertFalse(migrations.isEmpty());
        assertTrue(migrations.stream().allMatch(m -> !m.fromNode().equals(m.toNode())));
    }

    @Test
    void rejectsEmptyNodeListOrInvalidShardCount() {
        assertThrows(IllegalArgumentException.class, () -> new HashShardConsistentMapper(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new HashShardConsistentMapper(0, List.of("db-0")));
    }
}
