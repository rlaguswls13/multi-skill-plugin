package com.msp.sys.gcmonitor;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Monitors JVM garbage collector invocation counts and cumulative pause times via
 * {@link GarbageCollectorMXBean}, supporting stateful delta snapshots between polls.
 */
public final class JvmGcPauseMonitor {

    public record GcStat(String collectorName, long collectionCount, long collectionTimeMillis) {}

    public record GcDelta(long deltaCollections, long deltaTimeMillis, Map<String, GcStat> perCollector) {
        public GcDelta {
            perCollector = Map.copyOf(perCollector);
        }
    }

    private final Map<String, GcStat> lastSnapshot = new LinkedHashMap<>();

    public static Map<String, GcStat> currentStats() {
        return fromBeans(ManagementFactory.getGarbageCollectorMXBeans());
    }

    static Map<String, GcStat> fromBeans(List<GarbageCollectorMXBean> beans) {
        Map<String, GcStat> stats = new LinkedHashMap<>();
        for (GarbageCollectorMXBean bean : beans) {
            long count = Math.max(0L, bean.getCollectionCount());
            long time = Math.max(0L, bean.getCollectionTime());
            stats.put(bean.getName(), new GcStat(bean.getName(), count, time));
        }
        return stats;
    }

    public synchronized GcDelta pollDelta() {
        return computeDelta(currentStats());
    }

    synchronized GcDelta computeDelta(Map<String, GcStat> current) {
        long totalDeltaCount = 0L;
        long totalDeltaTime = 0L;
        Map<String, GcStat> deltas = new LinkedHashMap<>();
        for (Map.Entry<String, GcStat> e : current.entrySet()) {
            GcStat cur = e.getValue();
            GcStat prev = lastSnapshot.get(e.getKey());
            long dc = prev == null ? cur.collectionCount() : Math.max(0L, cur.collectionCount() - prev.collectionCount());
            long dt = prev == null ? cur.collectionTimeMillis() : Math.max(0L, cur.collectionTimeMillis() - prev.collectionTimeMillis());
            totalDeltaCount += dc;
            totalDeltaTime += dt;
            deltas.put(e.getKey(), new GcStat(e.getKey(), dc, dt));
            lastSnapshot.put(e.getKey(), cur);
        }
        return new GcDelta(totalDeltaCount, totalDeltaTime, deltas);
    }
}
