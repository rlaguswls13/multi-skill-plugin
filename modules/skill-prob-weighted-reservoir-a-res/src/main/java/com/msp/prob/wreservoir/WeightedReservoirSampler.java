package com.msp.prob.wreservoir;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * Single-pass Efraimidis-Spirakis A-Res weighted reservoir sampler selecting {@code k} items
 * without replacement with probability proportional to each item's positive weight.
 */
public final class WeightedReservoirSampler<T> {

    private record Entry<T>(T item, double key) {}

    private final int capacity;
    private final Random random;
    private final PriorityQueue<Entry<T>> minHeap;
    private long seenCount;

    public WeightedReservoirSampler(int capacity, Random random) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        this.random = Objects.requireNonNull(random, "random");
        this.minHeap = new PriorityQueue<>(capacity + 1, Comparator.comparingDouble(Entry::key));
    }

    public void offer(T item, double weight) {
        Objects.requireNonNull(item, "item");
        if (!(weight > 0.0) || Double.isInfinite(weight) || Double.isNaN(weight)) {
            throw new IllegalArgumentException("weight must be finite and positive: " + weight);
        }
        seenCount++;
        double u = Math.max(Double.MIN_VALUE, random.nextDouble());
        double key = Math.pow(u, 1.0 / weight);
        if (minHeap.size() < capacity) {
            minHeap.offer(new Entry<>(item, key));
        } else if (key > minHeap.peek().key()) {
            minHeap.poll();
            minHeap.offer(new Entry<>(item, key));
        }
    }

    public List<T> sample() {
        List<T> result = new ArrayList<>(minHeap.size());
        for (Entry<T> e : minHeap) result.add(e.item());
        return result;
    }

    public long seenCount() { return seenCount; }
}
