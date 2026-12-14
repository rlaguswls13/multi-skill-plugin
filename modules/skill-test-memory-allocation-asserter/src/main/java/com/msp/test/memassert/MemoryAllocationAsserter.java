package com.msp.test.memassert;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Objects;

/**
 * Thread-level heap memory allocation budget asserter using JVM ThreadMXBean allocated-bytes tracking (Pure Java 21).
 */
public final class MemoryAllocationAsserter {

    public record AllocationResult(long allocatedBytes, boolean threadPrecision) {
    }

    private MemoryAllocationAsserter() {
    }

    public static AllocationResult measure(Runnable action) {
        Objects.requireNonNull(action, "action");
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        if (bean instanceof com.sun.management.ThreadMXBean sunBean && sunBean.isThreadAllocatedMemorySupported()) {
            if (!sunBean.isThreadAllocatedMemoryEnabled()) {
                sunBean.setThreadAllocatedMemoryEnabled(true);
            }
            long before = sunBean.getCurrentThreadAllocatedBytes();
            action.run();
            long after = sunBean.getCurrentThreadAllocatedBytes();
            return new AllocationResult(Math.max(0L, after - before), true);
        }
        Runtime rt = Runtime.getRuntime();
        long before = rt.totalMemory() - rt.freeMemory();
        action.run();
        long after = rt.totalMemory() - rt.freeMemory();
        return new AllocationResult(Math.max(0L, after - before), false);
    }

    public static AllocationResult assertAllocatedAtMost(long maxBytes, Runnable action) {
        if (maxBytes < 0) throw new IllegalArgumentException("maxBytes must be >= 0");
        AllocationResult res = measure(action);
        if (res.allocatedBytes() > maxBytes) {
            throw new AssertionError("Allocation budget exceeded: allocated " + res.allocatedBytes()
                    + " bytes, max allowed " + maxBytes + " bytes");
        }
        return res;
    }
}
