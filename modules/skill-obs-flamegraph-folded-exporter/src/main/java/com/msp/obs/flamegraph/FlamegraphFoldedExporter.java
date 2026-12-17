package com.msp.obs.flamegraph;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Pure Java Brendan Gregg folded-stack Flamegraph exporter.
 * Aggregates stack samples as {@code frame1;frame2;leaf <weight>} sorted deterministically.
 */
public final class FlamegraphFoldedExporter {

    private final Map<String, Long> foldedCounts = new TreeMap<>();

    public synchronized void recordStack(List<String> rootToLeafFrames, long weight) {
        Objects.requireNonNull(rootToLeafFrames, "rootToLeafFrames");
        if (rootToLeafFrames.isEmpty()) throw new IllegalArgumentException("frames must not be empty");
        if (weight <= 0) throw new IllegalArgumentException("weight must be > 0");
        String key = String.join(";", rootToLeafFrames.stream()
                .map(f -> f.replace(';', '_').replace('\n', ' ').trim())
                .toList());
        foldedCounts.merge(key, weight, Long::sum);
    }

    public void recordThreadStackTrace(StackTraceElement[] stackTraceTopDown, long weight) {
        Objects.requireNonNull(stackTraceTopDown, "stackTraceTopDown");
        if (stackTraceTopDown.length == 0) return;
        List<String> rootToLeaf = new ArrayList<>(stackTraceTopDown.length);
        for (int i = stackTraceTopDown.length - 1; i >= 0; i--) {
            StackTraceElement el = stackTraceTopDown[i];
            rootToLeaf.add(el.getClassName() + "." + el.getMethodName());
        }
        recordStack(rootToLeaf, weight);
    }

    public synchronized String exportFoldedText() {
        StringBuilder sb = new StringBuilder();
        for (var e : foldedCounts.entrySet()) {
            sb.append(e.getKey()).append(' ').append(e.getValue()).append('\n');
        }
        return sb.toString();
    }

    public synchronized long totalWeight() {
        return foldedCounts.values().stream().mapToLong(Long::longValue).sum();
    }
}
