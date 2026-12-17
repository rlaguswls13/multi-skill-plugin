package com.msp.fin.inventory;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class InventoryCostingEngineTest {

    @Test
    void computesFifoAndLifoCogsAccurately() {
        var fifo = new InventoryCostingEngine(InventoryCostingEngine.Method.FIFO);
        fifo.purchase(10, new BigDecimal("10.00"));
        fifo.purchase(10, new BigDecimal("20.00"));
        assertEquals(new BigDecimal("200.00"), fifo.sell(15));
        assertEquals(new BigDecimal("100.00"), fifo.endingInventoryValue());

        var lifo = new InventoryCostingEngine(InventoryCostingEngine.Method.LIFO);
        lifo.purchase(10, new BigDecimal("10.00"));
        lifo.purchase(10, new BigDecimal("20.00"));
        assertEquals(new BigDecimal("250.00"), lifo.sell(15));
        assertEquals(new BigDecimal("50.00"), lifo.endingInventoryValue());
    }

    @Test
    void computesWeightedAverageCogs() {
        var avg = new InventoryCostingEngine(InventoryCostingEngine.Method.WEIGHTED_AVERAGE);
        avg.purchase(10, new BigDecimal("10.00"));
        avg.purchase(10, new BigDecimal("20.00"));
        assertEquals(new BigDecimal("150.00"), avg.sell(10));
        assertEquals(10L, avg.remainingQuantity());
    }

    @Test
    void rejectsOverselling() {
        var fifo = new InventoryCostingEngine(InventoryCostingEngine.Method.FIFO);
        fifo.purchase(5, BigDecimal.TEN);
        assertThrows(IllegalStateException.class, () -> fifo.sell(6));
    }
}
