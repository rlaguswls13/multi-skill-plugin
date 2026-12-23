package com.msp.cloud.failover;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegionFailoverPlannerTest {

    private static final RegionFailoverPlanner.FailoverPolicy POLICY =
            new RegionFailoverPlanner.FailoverPolicy(0.80, 0.90, 30L);

    @Test
    void staysOnPrimaryWhenHealthy() {
        var dec = RegionFailoverPlanner.evaluate(
                new RegionFailoverPlanner.RegionHealth("ap-northeast-2", 0.99, 0),
                new RegionFailoverPlanner.RegionHealth("ap-northeast-1", 0.99, 2),
                POLICY);
        assertEquals(RegionFailoverPlanner.Action.STAY_PRIMARY, dec.action());
    }

    @Test
    void triggersFailoverToDrWhenPrimaryDegradedAndDrReady() {
        var dec = RegionFailoverPlanner.evaluate(
                new RegionFailoverPlanner.RegionHealth("ap-northeast-2", 0.40, 0),
                new RegionFailoverPlanner.RegionHealth("ap-northeast-1", 0.98, 5),
                POLICY);
        assertEquals(RegionFailoverPlanner.Action.FAILOVER_TO_DR, dec.action());
        assertEquals("ap-northeast-1", dec.activeRegion());
    }

    @Test
    void holdsFailoverWhenDrLagExceedsRpo() {
        var dec = RegionFailoverPlanner.evaluate(
                new RegionFailoverPlanner.RegionHealth("ap-northeast-2", 0.40, 0),
                new RegionFailoverPlanner.RegionHealth("ap-northeast-1", 0.98, 120),
                POLICY);
        assertEquals(RegionFailoverPlanner.Action.DEGRADED_HOLD, dec.action());
    }
}
