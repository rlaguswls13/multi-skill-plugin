package com.msp.fin.walletguard;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 non-negative prepaid wallet with atomic hold, capture, and release guards.
 */
public final class PrepaidWalletBalanceGuard {

    private BigDecimal available;
    private final Map<String, BigDecimal> activeHolds = new HashMap<>();

    public PrepaidWalletBalanceGuard(BigDecimal initialBalance) {
        Objects.requireNonNull(initialBalance, "initialBalance must not be null");
        if (initialBalance.signum() < 0) {
            throw new IllegalArgumentException("initialBalance must be non-negative");
        }
        this.available = initialBalance;
    }

    public synchronized void deposit(BigDecimal amount) {
        requirePositive(amount);
        available = available.add(amount);
    }

    public synchronized boolean hold(String holdId, BigDecimal amount) {
        Objects.requireNonNull(holdId, "holdId must not be null");
        requirePositive(amount);
        if (activeHolds.containsKey(holdId) || available.compareTo(amount) < 0) {
            return false;
        }
        available = available.subtract(amount);
        activeHolds.put(holdId, amount);
        return true;
    }

    public synchronized boolean capture(String holdId) {
        BigDecimal held = activeHolds.remove(holdId);
        return held != null;
    }

    public synchronized boolean release(String holdId) {
        BigDecimal held = activeHolds.remove(holdId);
        if (held == null) {
            return false;
        }
        available = available.add(held);
        return true;
    }

    public synchronized BigDecimal availableBalance() {
        return available;
    }

    public synchronized BigDecimal heldBalance() {
        return activeHolds.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public synchronized BigDecimal totalBalance() {
        return available.add(heldBalance());
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
