package com.msp.obs.queuelag;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 producer/consumer offset lag tracker and drain ETA estimator.
 */
public final class QueueLagConsumerMonitor {

    public record PartitionOffsets(long producerOffset, long consumerOffset) {
        public long lag() {
            return Math.max(0L, producerOffset - consumerOffset);
        }
    }

    public record LagSummary(long totalLag, int partitionCount, Optional<Duration> drainEta) {
    }

    private final Map<Integer, PartitionOffsets> partitions = new ConcurrentHashMap<>();

    public void updateOffsets(int partition, long producerOffset, long consumerOffset) {
        if (producerOffset < 0 || consumerOffset < 0) {
            throw new IllegalArgumentException("Offsets must be non-negative");
        }
        partitions.put(partition, new PartitionOffsets(producerOffset, consumerOffset));
    }

    public long totalLag() {
        return partitions.values().stream().mapToLong(PartitionOffsets::lag).sum();
    }

    public long partitionLag(int partition) {
        PartitionOffsets po = partitions.get(partition);
        return po == null ? 0L : po.lag();
    }

    /**
     * Estimates drain ETA given current producer and consumer throughput (messages/second).
     * Returns empty when totalLag > 0 and consumerRate <= producerRate (not draining).
     */
    public LagSummary summarize(double producerRatePerSec, double consumerRatePerSec) {
        long lag = totalLag();
        if (lag == 0L) {
            return new LagSummary(0L, partitions.size(), Optional.of(Duration.ZERO));
        }
        double netDrainRate = consumerRatePerSec - producerRatePerSec;
        if (netDrainRate <= 0.0) {
            return new LagSummary(lag, partitions.size(), Optional.empty());
        }
        long etaMillis = (long) Math.ceil((lag / netDrainRate) * 1000.0);
        return new LagSummary(lag, partitions.size(), Optional.of(Duration.ofMillis(etaMillis)));
    }
}
