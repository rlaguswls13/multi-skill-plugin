package com.msp.obs.costattr;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BaggageCostAttributionTest {

    @Test
    void aggregatesAndRanksTopConsumers() {
        var attr = new BaggageCostAttribution();
        attr.record("acme", "search", 1500, 2.5);
        attr.record("acme", "search", 2500, 3.5);
        attr.record("beta", "export", 9000, 12.0);

        var top = attr.topConsumers(2);
        assertEquals("beta", top.get(0).tenant());
        assertEquals(12.0, top.get(0).totalCostUnits(), 1e-9);
        assertEquals("acme", top.get(1).tenant());
        assertEquals(2L, top.get(1).callCount());
        assertEquals(6.0, attr.totalCostForTenant("acme"), 1e-9);
    }

    @Test
    void returnsZeroForUnknownTenant() {
        assertEquals(0.0, new BaggageCostAttribution().totalCostForTenant("none"));
    }

    @Test
    void rejectsNegativeValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new BaggageCostAttribution().record("a", "f", -1, 1.0));
    }
}
