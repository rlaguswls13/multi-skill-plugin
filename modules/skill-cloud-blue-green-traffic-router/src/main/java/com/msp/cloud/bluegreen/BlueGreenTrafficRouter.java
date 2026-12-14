package com.msp.cloud.bluegreen;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Atomic Blue/Green deployment traffic router with instant switchover, rollback, and preview-header override (Pure Java 21).
 */
public final class BlueGreenTrafficRouter<T> {

    public enum Slot {
        BLUE, GREEN
    }

    public record RouteDecision<T>(Slot slot, T target, boolean previewOverride) {
    }

    private final T blueTarget;
    private final T greenTarget;
    private final AtomicReference<Slot> activeSlot;
    private final AtomicReference<Slot> previousSlot = new AtomicReference<>();

    public BlueGreenTrafficRouter(T blueTarget, T greenTarget, Slot initialActive) {
        this.blueTarget = Objects.requireNonNull(blueTarget, "blueTarget");
        this.greenTarget = Objects.requireNonNull(greenTarget, "greenTarget");
        this.activeSlot = new AtomicReference<>(Objects.requireNonNull(initialActive, "initialActive"));
    }

    public Slot activeSlot() {
        return activeSlot.get();
    }

    public Slot standbySlot() {
        return activeSlot.get() == Slot.BLUE ? Slot.GREEN : Slot.BLUE;
    }

    public synchronized Slot switchover() {
        Slot cur = activeSlot.get();
        Slot next = cur == Slot.BLUE ? Slot.GREEN : Slot.BLUE;
        previousSlot.set(cur);
        activeSlot.set(next);
        return next;
    }

    public synchronized Slot rollback() {
        Slot prev = previousSlot.getAndSet(null);
        if (prev == null) return activeSlot.get();
        activeSlot.set(prev);
        return prev;
    }

    public RouteDecision<T> route(String previewHeaderValue) {
        if ("blue".equalsIgnoreCase(previewHeaderValue)) {
            return new RouteDecision<>(Slot.BLUE, blueTarget, true);
        }
        if ("green".equalsIgnoreCase(previewHeaderValue)) {
            return new RouteDecision<>(Slot.GREEN, greenTarget, true);
        }
        Slot s = activeSlot.get();
        return new RouteDecision<>(s, s == Slot.BLUE ? blueTarget : greenTarget, false);
    }
}
