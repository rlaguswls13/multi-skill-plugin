package com.msp.val.entitlement;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class QuotaPlanEntitlementEngineTest {

    @Test
    void evaluatesFeaturesAndQuotasPerPlan() {
        var engine = new QuotaPlanEntitlementEngine()
                .registerPlan(new QuotaPlanEntitlementEngine.PlanSpec("FREE", Set.of("basic"), Map.of("seats", 3L)))
                .registerPlan(new QuotaPlanEntitlementEngine.PlanSpec("ENT", Set.of("*"), Map.of("seats", -1L)));

        assertTrue(engine.hasFeature("FREE", "basic"));
        assertFalse(engine.hasFeature("FREE", "sso"));
        assertTrue(engine.hasFeature("ENT", "sso"));

        var ok = engine.checkQuota("FREE", "seats", 2, 1);
        assertTrue(ok.allowed());
        assertEquals(0L, ok.remaining());

        assertFalse(engine.checkQuota("FREE", "seats", 3, 1).allowed());
        assertTrue(engine.checkQuota("ENT", "seats", 9999, 100).allowed());
    }

    @Test
    void returnsDeniedForUnknownPlanOrMetric() {
        var engine = new QuotaPlanEntitlementEngine();
        assertFalse(engine.hasFeature("NONE", "x"));
        assertFalse(engine.checkQuota("NONE", "seats", 0, 1).allowed());
    }

    @Test
    void rejectsNegativeUsage() {
        assertThrows(IllegalArgumentException.class,
                () -> new QuotaPlanEntitlementEngine().checkQuota("FREE", "seats", -1, 1));
    }
}
