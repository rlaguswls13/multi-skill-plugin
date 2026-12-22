package com.msp.fin.aml;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AmlVelocityRuleCheckerTest {

    private final AmlVelocityRuleChecker.Policy policy =
            new AmlVelocityRuleChecker.Policy(10_000_000L, 25_000_000L, Duration.ofHours(24), 3);

    @Test
    void detectsStructuringSmurfingAcrossSplitTransfers() {
        Instant t0 = Instant.parse("2026-01-01T10:00:00Z");
        var history = List.of(
                new AmlVelocityRuleChecker.Transfer("acc-1", 8_500_000L, t0.minus(Duration.ofHours(2))),
                new AmlVelocityRuleChecker.Transfer("acc-1", 8_500_000L, t0.minus(Duration.ofHours(1))));
        var candidate = new AmlVelocityRuleChecker.Transfer("acc-1", 8_500_000L, t0);

        var res = AmlVelocityRuleChecker.evaluate(candidate, history, policy);
        assertTrue(res.flagged());
        assertTrue(res.alerts().contains(AmlVelocityRuleChecker.AlertCode.STRUCTURING_SMURFING));
        assertTrue(res.alerts().contains(AmlVelocityRuleChecker.AlertCode.CUMULATIVE_WINDOW_BREACH));
    }

    @Test
    void flagsSingleCtrHighValueTransfer() {
        var tx = new AmlVelocityRuleChecker.Transfer("acc-2", 12_000_000L, Instant.now());
        var res = AmlVelocityRuleChecker.evaluate(tx, List.of(), policy);
        assertTrue(res.alerts().contains(AmlVelocityRuleChecker.AlertCode.CTR_SINGLE_HIGH_VALUE));
    }

    @Test
    void clearsNormalLowValueTransfer() {
        var tx = new AmlVelocityRuleChecker.Transfer("acc-3", 500_000L, Instant.now());
        assertFalse(AmlVelocityRuleChecker.evaluate(tx, List.of(), policy).flagged());
    }
}
