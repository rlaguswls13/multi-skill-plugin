package com.msp.fin.pointfifo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe FIFO (First-In-First-Out / earliest-expiring-first) point and mileage ledger
 * supporting lot earning, expiration-priority deduction, overdue lot expiration, and
 * available / expiring-soon balance reporting.
 */
public final class PointFifoLedger {

    private final Map<String, PointLot> lotsById = new LinkedHashMap<>();
    private final List<String> insertionOrder = new ArrayList<>();

    /**
     * Earns a new point lot with an explicit expiration date (inclusive).
     */
    public synchronized PointLot earn(
            String lotId, long amount, LocalDate earnedDate, LocalDate expiryDate, String memo) {
        PointLot lot = new PointLot(lotId, amount, amount, earnedDate, expiryDate, memo);
        if (lotsById.containsKey(lot.lotId())) {
            throw new IllegalArgumentException("Duplicate lotId: " + lot.lotId());
        }
        lotsById.put(lot.lotId(), lot);
        insertionOrder.add(lot.lotId());
        return lot;
    }

    /**
     * Deducts {@code amount} points as of {@code asOfDate}, consuming active non-expired lots
     * in ascending order of {@code expiryDate}, then {@code earnedDate}, then insertion order.
     */
    public synchronized DeductionResult deduct(String transactionId, long amount, LocalDate asOfDate) {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("transactionId must not be blank");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Deduction amount must be strictly positive: " + amount);
        }
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");

        List<PointLot> activeLots = getActiveLots(asOfDate);
        long available = activeLots.stream().mapToLong(PointLot::remainingAmount).sum();
        if (available < amount) {
            throw new IllegalStateException(
                    "Insufficient available points as of " + asOfDate + ": requested=" + amount + ", available=" + available);
        }

        long toDeduct = amount;
        List<DeductionAllocation> allocations = new ArrayList<>();
        for (PointLot lot : activeLots) {
            if (toDeduct == 0) {
                break;
            }
            long take = Math.min(lot.remainingAmount(), toDeduct);
            PointLot updated = lot.withRemainingAmount(lot.remainingAmount() - take);
            lotsById.put(updated.lotId(), updated);
            allocations.add(new DeductionAllocation(updated.lotId(), take, updated.expiryDate()));
            toDeduct -= take;
        }

        long remainingAfter = available - amount;
        return new DeductionResult(transactionId.trim(), amount, amount, allocations, remainingAfter);
    }

    /**
     * Explicitly expires all overdue lots ({@code expiryDate < asOfDate}) that still have remaining points.
     */
    public synchronized ExpiryReport expireOverdueLots(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        long expiredTotal = 0;
        List<String> expiredIds = new ArrayList<>();

        for (String id : insertionOrder) {
            PointLot lot = lotsById.get(id);
            if (lot.remainingAmount() > 0 && lot.isExpiredAsOf(asOfDate)) {
                expiredTotal += lot.remainingAmount();
                expiredIds.add(lot.lotId());
                lotsById.put(id, lot.withRemainingAmount(0L));
            }
        }
        return new ExpiryReport(asOfDate, expiredTotal, expiredIds, getAvailableBalance(asOfDate));
    }

    /**
     * Returns total non-expired remaining points as of {@code asOfDate}.
     */
    public synchronized long getAvailableBalance(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        long total = 0;
        for (PointLot lot : lotsById.values()) {
            if (lot.remainingAmount() > 0 && !lot.isExpiredAsOf(asOfDate)) {
                total += lot.remainingAmount();
            }
        }
        return total;
    }

    /**
     * Returns total remaining points expiring between {@code asOfDate} and {@code asOfDate.plusDays(withinDays)} inclusive.
     */
    public synchronized long getExpiringSoonBalance(LocalDate asOfDate, int withinDays) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        if (withinDays < 0) {
            throw new IllegalArgumentException("withinDays must be non-negative: " + withinDays);
        }
        LocalDate cutoff = asOfDate.plusDays(withinDays);
        long total = 0;
        for (PointLot lot : lotsById.values()) {
            if (lot.remainingAmount() > 0
                    && !lot.isExpiredAsOf(asOfDate)
                    && !lot.expiryDate().isAfter(cutoff)) {
                total += lot.remainingAmount();
            }
        }
        return total;
    }

    /**
     * Returns all active non-expired lots with {@code remainingAmount > 0}, ordered by
     * {@code expiryDate} asc, {@code earnedDate} asc, and insertion order.
     */
    public synchronized List<PointLot> getActiveLots(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        List<PointLot> active = new ArrayList<>();
        for (String id : insertionOrder) {
            PointLot lot = lotsById.get(id);
            if (lot.remainingAmount() > 0 && !lot.isExpiredAsOf(asOfDate)) {
                active.add(lot);
            }
        }
        active.sort(Comparator
                .comparing(PointLot::expiryDate)
                .thenComparing(PointLot::earnedDate)
                .thenComparingInt(lot -> insertionOrder.indexOf(lot.lotId())));
        return List.copyOf(active);
    }
}
