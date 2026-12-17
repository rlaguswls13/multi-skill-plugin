package com.msp.fin.inventory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Pure Java FIFO, LIFO, and Moving Weighted-Average inventory costing &amp; COGS calculator.
 */
public final class InventoryCostingEngine {

    public enum Method { FIFO, LIFO, WEIGHTED_AVERAGE }

    private static final class Lot {
        long qty;
        BigDecimal unitCost;

        Lot(long qty, BigDecimal unitCost) {
            this.qty = qty;
            this.unitCost = unitCost;
        }
    }

    private final Method method;
    private final Deque<Lot> lots = new ArrayDeque<>();
    private long totalQty;
    private BigDecimal totalCost = BigDecimal.ZERO;

    public InventoryCostingEngine(Method method) {
        this.method = Objects.requireNonNull(method, "method");
    }

    public void purchase(long quantity, BigDecimal unitCost) {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be > 0");
        Objects.requireNonNull(unitCost, "unitCost");
        if (unitCost.signum() < 0) throw new IllegalArgumentException("unitCost must be >= 0");
        lots.addLast(new Lot(quantity, unitCost));
        totalQty += quantity;
        totalCost = totalCost.add(unitCost.multiply(BigDecimal.valueOf(quantity)));
    }

    public BigDecimal sell(long quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be > 0");
        if (quantity > totalQty) throw new IllegalStateException("Insufficient inventory: " + totalQty);

        if (method == Method.WEIGHTED_AVERAGE) {
            BigDecimal avg = totalCost.divide(BigDecimal.valueOf(totalQty), 6, RoundingMode.HALF_UP);
            BigDecimal cogs = avg.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
            totalQty -= quantity;
            totalCost = totalQty == 0 ? BigDecimal.ZERO : totalCost.subtract(cogs);
            return cogs;
        }

        long remaining = quantity;
        BigDecimal cogs = BigDecimal.ZERO;
        while (remaining > 0) {
            Lot lot = (method == Method.FIFO) ? lots.peekFirst() : lots.peekLast();
            long take = Math.min(remaining, lot.qty);
            cogs = cogs.add(lot.unitCost.multiply(BigDecimal.valueOf(take)));
            lot.qty -= take;
            remaining -= take;
            if (lot.qty == 0) {
                if (method == Method.FIFO) lots.pollFirst();
                else lots.pollLast();
            }
        }
        totalQty -= quantity;
        totalCost = totalCost.subtract(cogs);
        return cogs.setScale(2, RoundingMode.HALF_UP);
    }

    public long remainingQuantity() { return totalQty; }
    public BigDecimal endingInventoryValue() { return totalCost.setScale(2, RoundingMode.HALF_UP); }
}
