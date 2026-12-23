package com.msp.cloud.dualkey;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DualKeySecretRotationManagerTest {

    @Test
    void acceptsBothCurrentAndPreviousDuringGraceWindow() {
        var mgr = new DualKeySecretRotationManager("k1");
        mgr.rotate("k2");
        assertEquals("k2", mgr.currentKey());
        assertTrue(mgr.verify("k2"));
        assertTrue(mgr.verify("k1"));
        assertFalse(mgr.verify("k0"));
    }

    @Test
    void revokePreviousInvalidatesOldKey() {
        var mgr = new DualKeySecretRotationManager("k1");
        mgr.rotate("k2");
        mgr.revokePrevious();
        assertTrue(mgr.verify("k2"));
        assertFalse(mgr.verify("k1"));
    }

    @Test
    void rejectsNullCandidate() {
        assertFalse(new DualKeySecretRotationManager("k1").verify(null));
    }
}
