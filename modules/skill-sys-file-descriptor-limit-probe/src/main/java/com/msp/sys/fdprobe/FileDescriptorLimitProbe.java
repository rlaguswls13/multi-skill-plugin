package com.msp.sys.fdprobe;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;

/**
 * Probes JVM open and maximum file descriptors on Unix/Linux (via {@code UnixOperatingSystemMXBean}
 * reflection) with graceful unsupported fallback on Windows, and evaluates usage severity.
 */
public final class FileDescriptorLimitProbe {

    public enum Status { OK, WARNING, CRITICAL, UNSUPPORTED }

    public record ProbeSnapshot(long openCount, long maxCount, double usageRatio, Status status) {}

    private FileDescriptorLimitProbe() {
    }

    public static ProbeSnapshot probe(double warningRatio, double criticalRatio) {
        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        long open = invokeLongGetter(os, "getOpenFileDescriptorCount");
        long max = invokeLongGetter(os, "getMaxFileDescriptorCount");
        return evaluate(open, max, warningRatio, criticalRatio);
    }

    public static ProbeSnapshot evaluate(long openCount, long maxCount, double warningRatio, double criticalRatio) {
        if (warningRatio <= 0.0 || criticalRatio <= warningRatio || criticalRatio > 1.0) {
            throw new IllegalArgumentException("Require 0 < warningRatio < criticalRatio <= 1.0");
        }
        if (openCount < 0 || maxCount <= 0) {
            return new ProbeSnapshot(openCount, maxCount, -1.0, Status.UNSUPPORTED);
        }
        double ratio = (double) openCount / maxCount;
        Status status = ratio >= criticalRatio ? Status.CRITICAL
                : (ratio >= warningRatio ? Status.WARNING : Status.OK);
        return new ProbeSnapshot(openCount, maxCount, ratio, status);
    }

    private static long invokeLongGetter(Object target, String methodName) {
        try {
            Class<?> unixMxBean = Class.forName("com.sun.management.UnixOperatingSystemMXBean");
            if (!unixMxBean.isInstance(target)) {
                return -1L;
            }
            Object val = unixMxBean.getMethod(methodName).invoke(target);
            return val instanceof Number n ? n.longValue() : -1L;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1L;
        }
    }
}
