package com.msp.net.srv;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;

/**
 * RFC 2782 DNS SRV priority-tier and weighted target selector (Pure Java 21).
 */
public final class SrvWeightedSelector {

    public record SrvRecord(int priority, int weight, int port, String target) {
        public SrvRecord {
            if (priority < 0 || priority > 65535) throw new IllegalArgumentException("priority out of range");
            if (weight < 0 || weight > 65535) throw new IllegalArgumentException("weight out of range");
            if (port < 0 || port > 65535) throw new IllegalArgumentException("port out of range");
            Objects.requireNonNull(target, "target");
        }

        public boolean isServiceUnavailableMarker() {
            return ".".equals(target.trim());
        }
    }

    private SrvWeightedSelector() {
    }

    public static Optional<SrvRecord> selectOne(List<SrvRecord> records, Random random) {
        List<SrvRecord> ordered = orderCandidates(records, random);
        return ordered.isEmpty() ? Optional.empty() : Optional.of(ordered.get(0));
    }

    /**
     * Orders SRV targets per RFC 2782: ascending priority groups, weighted random order within each priority tier.
     */
    public static List<SrvRecord> orderCandidates(List<SrvRecord> records, Random random) {
        Objects.requireNonNull(records, "records");
        Objects.requireNonNull(random, "random");

        TreeMap<Integer, List<SrvRecord>> byPriority = new TreeMap<>();
        for (SrvRecord r : records) {
            if (r.isServiceUnavailableMarker()) continue;
            byPriority.computeIfAbsent(r.priority(), k -> new ArrayList<>()).add(r);
        }

        List<SrvRecord> result = new ArrayList<>();
        for (List<SrvRecord> tier : byPriority.values()) {
            // Put weight==0 records first before running sum per RFC 2782
            List<SrvRecord> pool = new ArrayList<>(tier);
            pool.sort(Comparator.comparingInt(SrvRecord::weight));
            while (!pool.isEmpty()) {
                int totalWeight = pool.stream().mapToInt(SrvRecord::weight).sum();
                if (totalWeight == 0) {
                    int idx = random.nextInt(pool.size());
                    result.add(pool.remove(idx));
                } else {
                    int pick = random.nextInt(totalWeight + 1);
                    int running = 0;
                    int chosenIdx = pool.size() - 1;
                    for (int i = 0; i < pool.size(); i++) {
                        running += pool.get(i).weight();
                        if (running >= pick) {
                            chosenIdx = i;
                            break;
                        }
                    }
                    result.add(pool.remove(chosenIdx));
                }
            }
        }
        return List.copyOf(result);
    }
}
