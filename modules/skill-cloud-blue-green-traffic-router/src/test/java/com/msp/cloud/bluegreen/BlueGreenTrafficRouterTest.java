package com.msp.cloud.bluegreen;

import com.msp.cloud.bluegreen.BlueGreenTrafficRouter.Slot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlueGreenTrafficRouterTest {

    @Test
    void switchesOverAndRollsBackAtomically() {
        var router = new BlueGreenTrafficRouter<>("v1-blue", "v2-green", Slot.BLUE);
        assertEquals("v1-blue", router.route(null).target());
        assertEquals(Slot.GREEN, router.standbySlot());

        assertEquals(Slot.GREEN, router.switchover());
        assertEquals("v2-green", router.route(null).target());

        assertEquals(Slot.BLUE, router.rollback());
        assertEquals("v1-blue", router.route(null).target());
    }

    @Test
    void allowsPreviewHeaderOverrideToStandbySlot() {
        var router = new BlueGreenTrafficRouter<>("blue-ep", "green-ep", Slot.BLUE);
        var decision = router.route("GREEN");
        assertTrue(decision.previewOverride());
        assertEquals(Slot.GREEN, decision.slot());
        assertEquals("green-ep", decision.target());
    }

    @Test
    void rollbackWithoutPriorSwitchIsNoOp() {
        var router = new BlueGreenTrafficRouter<>("b", "g", Slot.BLUE);
        assertEquals(Slot.BLUE, router.rollback());
    }
}
