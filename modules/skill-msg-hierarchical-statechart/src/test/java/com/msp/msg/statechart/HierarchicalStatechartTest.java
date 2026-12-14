package com.msp.msg.statechart;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HierarchicalStatechartTest {

    @Test
    void inheritsTransitionsFromParentState() {
        var sc = new HierarchicalStatechart("PROCESSING")
                .defineState("PROCESSING", "ACTIVE")
                .defineState("SHIPPING", "ACTIVE")
                .addTransition("PROCESSING", "SHIP", "SHIPPING")
                .addTransition("ACTIVE", "CANCEL", "CANCELLED");

        assertTrue(sc.isInState("ACTIVE"));
        assertTrue(sc.trigger("SHIP"));
        assertEquals("SHIPPING", sc.currentState());
        assertTrue(sc.trigger("CANCEL")); // inherited from ACTIVE
        assertEquals("CANCELLED", sc.currentState());
    }

    @Test
    void childTransitionOverridesParentTransition() {
        var sc = new HierarchicalStatechart("CHILD")
                .defineState("CHILD", "PARENT")
                .addTransition("PARENT", "GO", "P_TARGET")
                .addTransition("CHILD", "GO", "C_TARGET");
        assertTrue(sc.trigger("GO"));
        assertEquals("C_TARGET", sc.currentState());
    }

    @Test
    void returnsFalseForUnhandledEvent() {
        var sc = new HierarchicalStatechart("IDLE");
        assertFalse(sc.trigger("UNKNOWN"));
        assertEquals("IDLE", sc.currentState());
    }
}
