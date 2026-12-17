package com.msp.fin.orderbook;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.TreeMap;

/**
 * Pure Java Price-Time Priority Limit Order Book Matching Engine.
 * Prices are represented in integer minor units (e.g., ticks/cents) for exact deterministic matching.
 */
public final class OrderBookMatchingLite {

    public enum Side { BUY, SELL }

    public record TradeFill(String buyOrderId, String sellOrderId, long price, long quantity) {}

    private static final class BookOrder {
        final String orderId;
        final Side side;
        final long price;
        long remainingQty;

        BookOrder(String orderId, Side side, long price, long remainingQty) {
            this.orderId = orderId;
            this.side = side;
            this.price = price;
            this.remainingQty = remainingQty;
        }
    }

    private final TreeMap<Long, Deque<BookOrder>> bids = new TreeMap<>(Comparator.reverseOrder());
    private final TreeMap<Long, Deque<BookOrder>> asks = new TreeMap<>();

    public List<TradeFill> submitLimitOrder(String orderId, Side side, long price, long quantity) {
        if (orderId == null || orderId.isBlank()) throw new IllegalArgumentException("orderId blank");
        Objects.requireNonNull(side, "side");
        if (price <= 0 || quantity <= 0) throw new IllegalArgumentException("price and quantity must be > 0");

        BookOrder incoming = new BookOrder(orderId, side, price, quantity);
        List<TradeFill> fills = new ArrayList<>();

        TreeMap<Long, Deque<BookOrder>> opposite = (side == Side.BUY) ? asks : bids;
        while (incoming.remainingQty > 0 && !opposite.isEmpty()) {
            long bestPrice = opposite.firstKey();
            boolean crosses = (side == Side.BUY) ? (price >= bestPrice) : (price <= bestPrice);
            if (!crosses) break;

            Deque<BookOrder> levelQueue = opposite.get(bestPrice);
            while (incoming.remainingQty > 0 && !levelQueue.isEmpty()) {
                BookOrder resting = levelQueue.peekFirst();
                long fillQty = Math.min(incoming.remainingQty, resting.remainingQty);
                incoming.remainingQty -= fillQty;
                resting.remainingQty -= fillQty;
                String buyId = (side == Side.BUY) ? incoming.orderId : resting.orderId;
                String sellId = (side == Side.SELL) ? incoming.orderId : resting.orderId;
                fills.add(new TradeFill(buyId, sellId, resting.price, fillQty));
                if (resting.remainingQty == 0) {
                    levelQueue.pollFirst();
                }
            }
            if (levelQueue.isEmpty()) {
                opposite.remove(bestPrice);
            }
        }

        if (incoming.remainingQty > 0) {
            TreeMap<Long, Deque<BookOrder>> ownBook = (side == Side.BUY) ? bids : asks;
            ownBook.computeIfAbsent(price, k -> new ArrayDeque<>()).addLast(incoming);
        }
        return List.copyOf(fills);
    }

    public OptionalLong bestBid() {
        return bids.isEmpty() ? OptionalLong.empty() : OptionalLong.of(bids.firstKey());
    }

    public OptionalLong bestAsk() {
        return asks.isEmpty() ? OptionalLong.empty() : OptionalLong.of(asks.firstKey());
    }
}
