package com.msp.sql.hashshard;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.CRC32;

/**
 * Deterministic logical-to-physical database shard router mapping keys to fixed logical shards
 * (default 1,024) and assigning logical shards evenly across physical DB nodes with rebalance diffing.
 */
public final class HashShardConsistentMapper {

    public record RouteResult(int logicalShard, String physicalNode) {}

    public record ShardMigration(int logicalShard, String fromNode, String toNode) {}

    private final int logicalShardCount;
    private final String[] shardToNode;

    public HashShardConsistentMapper(List<String> physicalNodes) {
        this(1024, physicalNodes);
    }

    public HashShardConsistentMapper(int logicalShardCount, List<String> physicalNodes) {
        if (logicalShardCount <= 0) {
            throw new IllegalArgumentException("logicalShardCount must be positive");
        }
        Objects.requireNonNull(physicalNodes, "physicalNodes cannot be null");
        if (physicalNodes.isEmpty()) {
            throw new IllegalArgumentException("physicalNodes cannot be empty");
        }
        this.logicalShardCount = logicalShardCount;
        this.shardToNode = new String[logicalShardCount];
        int nodeCount = physicalNodes.size();
        for (int s = 0; s < logicalShardCount; s++) {
            this.shardToNode[s] = physicalNodes.get(s % nodeCount);
        }
    }

    public int logicalShardFor(String shardKey) {
        Objects.requireNonNull(shardKey, "shardKey cannot be null");
        CRC32 crc = new CRC32();
        crc.update(shardKey.getBytes(StandardCharsets.UTF_8));
        return (int) (crc.getValue() % logicalShardCount);
    }

    public RouteResult route(String shardKey) {
        int shard = logicalShardFor(shardKey);
        return new RouteResult(shard, shardToNode[shard]);
    }

    public Map<String, Integer> nodeDistribution() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String n : shardToNode) {
            counts.merge(n, 1, Integer::sum);
        }
        return Collections.unmodifiableMap(counts);
    }

    public List<ShardMigration> planRebalance(List<String> newPhysicalNodes) {
        HashShardConsistentMapper target = new HashShardConsistentMapper(logicalShardCount, newPhysicalNodes);
        List<ShardMigration> migrations = new ArrayList<>();
        for (int s = 0; s < logicalShardCount; s++) {
            if (!this.shardToNode[s].equals(target.shardToNode[s])) {
                migrations.add(new ShardMigration(s, this.shardToNode[s], target.shardToNode[s]));
            }
        }
        return List.copyOf(migrations);
    }

    public int logicalShardCount() {
        return logicalShardCount;
    }
}
