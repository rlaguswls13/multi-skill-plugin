package com.msp.obs.alertrouter;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AlertDedupGroupingRouterTest {

    @Test
    void deduplicatesIdenticalAlertsAndGroupsByService() {
        var router = new AlertDedupGroupingRouter(List.of("service"));
        var a1 = new AlertDedupGroupingRouter.AlertEvent("HighCPU", "crit", Map.of("service", "api", "host", "h1"), "cpu");
        var a1Dup = new AlertDedupGroupingRouter.AlertEvent("HighCPU", "crit", Map.of("host", "h1", "service", "api"), "cpu2");
        var a2 = new AlertDedupGroupingRouter.AlertEvent("HighMem", "warn", Map.of("service", "api", "host", "h2"), "mem");
        var b1 = new AlertDedupGroupingRouter.AlertEvent("DbDown", "crit", Map.of("service", "db"), "down");

        var grouped = router.deduplicateAndGroup(List.of(a1, a1Dup, a2, b1));
        assertEquals(2, grouped.size());
        assertEquals(2, grouped.get("service=api").size());
        assertEquals(1, grouped.get("service=db").size());
    }

    @Test
    void fallsBackToWildcardWhenGroupLabelMissing() {
        var router = new AlertDedupGroupingRouter(List.of("env"));
        var e = new AlertDedupGroupingRouter.AlertEvent("DiskFull", "warn", Map.of(), "");
        assertTrue(router.deduplicateAndGroup(List.of(e)).containsKey("env=*"));
    }

    @Test
    void handlesEmptyEventList() {
        var router = new AlertDedupGroupingRouter(List.of("service"));
        assertTrue(router.deduplicateAndGroup(List.of()).isEmpty());
    }
}
