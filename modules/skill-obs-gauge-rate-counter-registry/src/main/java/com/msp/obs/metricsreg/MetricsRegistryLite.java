package com.msp.obs.metricsreg;

import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.DoubleSupplier;

/**
 * Lightweight thread-safe Counter and Gauge metrics registry with Prometheus exposition text export.
 */
public final class MetricsRegistryLite {

    private final Map<String, LongAdder> counters = new ConcurrentHashMap<>();
    private final Map<String, DoubleSupplier> gauges = new ConcurrentHashMap<>();
    private final Map<String, DoubleAdder> doubleCounters = new ConcurrentHashMap<>();

    public void incrementCounter(String name) {
        incrementCounter(name, 1L);
    }

    public void incrementCounter(String name, long delta) {
        Objects.requireNonNull(name, "name");
        if (delta < 0) throw new IllegalArgumentException("Counter delta must not be negative");
        counters.computeIfAbsent(name, k -> new LongAdder()).add(delta);
    }

    public long counterValue(String name) {
        LongAdder a = counters.get(name);
        return a == null ? 0L : a.sum();
    }

    public void addDoubleCounter(String name, double delta) {
        Objects.requireNonNull(name, "name");
        if (delta < 0.0) throw new IllegalArgumentException("Counter delta must not be negative");
        doubleCounters.computeIfAbsent(name, k -> new DoubleAdder()).add(delta);
    }

    public void registerGauge(String name, DoubleSupplier supplier) {
        gauges.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(supplier, "supplier"));
    }

    public double gaugeValue(String name) {
        DoubleSupplier s = gauges.get(name);
        return s == null ? Double.NaN : s.getAsDouble();
    }

    public String exportPrometheusText() {
        StringBuilder sb = new StringBuilder();
        new TreeMap<>(counters).forEach((k, v) ->
                sb.append("# TYPE ").append(k).append(" counter\n")
                  .append(k).append(' ').append(v.sum()).append('\n'));
        new TreeMap<>(doubleCounters).forEach((k, v) ->
                sb.append("# TYPE ").append(k).append(" counter\n")
                  .append(k).append(' ').append(v.sum()).append('\n'));
        new TreeMap<>(gauges).forEach((k, v) ->
                sb.append("# TYPE ").append(k).append(" gauge\n")
                  .append(k).append(' ').append(v.getAsDouble()).append('\n'));
        return sb.toString();
    }
}
