package com.msp.fin.orderbook;

import org.junit.jupiter.api.Test;

import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class OrderBookMatchingLiteTest {

    @Test
    void matchesPriceTimePriorityWithPartialFill() {
        var book = new OrderBookMatchingLite();
        assertTrue(book.submitLimitOrder("s1", OrderBookMatchingLite.Side.SELL, 100, 10).isEmpty());
        assertTrue(book.submitLimitOrder("s2", OrderBookMatchingLite.Side.SELL, 105, 5).isEmpty());

        var fills = book.submitLimitOrder("b1", OrderBookMatchingLite.Side.BUY, 105, 12);
        assertEquals(2, fills.size());
        assertEquals(100, fills.get(0).price());
        assertEquals(10, fills.get(0).quantity());
        assertEquals(105, fills.get(1).price());
        assertEquals(2, fills.get(1).quantity());
        assertEquals(OptionalLong.of(105), book.bestAsk());
        assertEquals(OptionalLong.empty(), book.bestBid());
    }

    @Test
    void restsNonCrossingLimitOrdersOnBook() {
        var book = new OrderBookMatchingLite();
        book.submitLimitOrder("b1", OrderBookMatchingLite.Side.BUY, 99, 5);
        book.submitLimitOrder("s1", OrderBookMatchingLite.Side.SELL, 101, 5);
        assertEquals(OptionalLong.of(99), book.bestBid());
        assertEquals(OptionalLong.of(101), book.bestAsk());
    }

    @Test
    void rejectsNonPositivePriceOrQuantity() {
        var book = new OrderBookMatchingLite();
        assertThrows(IllegalArgumentException.class,
                () -> book.submitLimitOrder("x", OrderBookMatchingLite.Side.BUY, 0, 10));
    }
}
