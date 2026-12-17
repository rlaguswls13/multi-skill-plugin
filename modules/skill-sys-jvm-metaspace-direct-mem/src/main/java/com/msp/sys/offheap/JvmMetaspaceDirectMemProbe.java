package com.msp.sys.offheap;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure Java JVM Metaspace, Non-Heap Memory Pools, and Direct/Mapped BufferPool memory probe.
 */
public final class JvmMetaspaceDirectMemProbe {

    public record PoolSnapshot(String name, long usedBytes, long committedBytes, long maxBytes) {}

    public record OffHeapSnapshot(
            PoolSnapshot metaspace,
            PoolSnapshot directBuffers,
            PoolSnapshot mappedBuffers,
            Map<String, PoolSnapshot> nonHeapPools
    ) {
        public OffHeapSnapshot {
            nonHeapPools = Collections.unmodifiableMap(new LinkedHashMap<>(nonHeapPools));
        }

        public long totalOffHeapUsedBytes() {
            long sum = 0L;
            if (metaspace != null) sum += Math.max(0L, metaspace.usedBytes());
            if (directBuffers != null) sum += Math.max(0L, directBuffers.usedBytes());
            if (mappedBuffers != null) sum += Math.max(0L, mappedBuffers.usedBytes());
            return sum;
        }
    }

    private JvmMetaspaceDirectMemProbe() {
    }

    public static OffHeapSnapshot sample() {
        Map<String, PoolSnapshot> nonHeap = new LinkedHashMap<>();
        PoolSnapshot metaspace = null;
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.NON_HEAP) {
                MemoryUsage usage = pool.getUsage();
                if (usage != null) {
                    PoolSnapshot snap = new PoolSnapshot(pool.getName(), usage.getUsed(), usage.getCommitted(), usage.getMax());
                    nonHeap.put(pool.getName(), snap);
                    if ("Metaspace".equalsIgnoreCase(pool.getName())) {
                        metaspace = snap;
                    }
                }
            }
        }
        PoolSnapshot direct = new PoolSnapshot("direct", 0, 0, -1);
        PoolSnapshot mapped = new PoolSnapshot("mapped", 0, 0, -1);
        for (BufferPoolMXBean bp : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
            PoolSnapshot snap = new PoolSnapshot(bp.getName(), bp.getMemoryUsed(), bp.getTotalCapacity(), -1);
            if ("direct".equalsIgnoreCase(bp.getName())) direct = snap;
            else if ("mapped".equalsIgnoreCase(bp.getName())) mapped = snap;
        }
        return new OffHeapSnapshot(metaspace, direct, mapped, nonHeap);
    }
}
