package com.msp.sys.procmetrics;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.OperatingSystemMXBean;

/**
 * Captures current JVM/OS process CPU load, processor count, and heap/non-heap memory usage snapshots
 * using standard {@code java.lang.management} MXBeans.
 */
public final class ProcessCpuMemSampler {

    public record ResourceSnapshot(
            long pid,
            int availableProcessors,
            double processCpuLoad,
            long heapUsedBytes,
            long heapCommittedBytes,
            long heapMaxBytes,
            long nonHeapUsedBytes) {
        public double heapUtilizationRatio() {
            return heapMaxBytes > 0 ? (double) heapUsedBytes / heapMaxBytes : 0.0;
        }
    }

    private ProcessCpuMemSampler() {}

    public static ResourceSnapshot sample() {
        long pid = ProcessHandle.current().pid();
        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        double cpuLoad = -1.0;
        if (os instanceof com.sun.management.OperatingSystemMXBean sunOs) {
            cpuLoad = sunOs.getProcessCpuLoad();
        }
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = mem.getHeapMemoryUsage();
        MemoryUsage nonHeap = mem.getNonHeapMemoryUsage();
        return new ResourceSnapshot(
                pid,
                os.getAvailableProcessors(),
                cpuLoad,
                heap.getUsed(),
                heap.getCommitted(),
                heap.getMax(),
                nonHeap.getUsed()
        );
    }
}
