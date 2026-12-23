package com.msp.crypto.recoverycodes;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OtpBackupRecoveryCodesTest {

    @Test
    void generatesFormattedCodesAndVerifiesOnce() {
        var batch = OtpBackupRecoveryCodes.generateBatch(8, 4, 2);
        assertEquals(8, batch.plaintextCodes().size());
        assertEquals(8, batch.storedCodes().size());
        assertTrue(batch.plaintextCodes().get(0).matches("[A-Z2-9]{4}-[A-Z2-9]{4}"));

        String target = batch.plaintextCodes().get(3);
        var first = OtpBackupRecoveryCodes.verifyAndConsume(target.toLowerCase().replace("-", " "), batch.storedCodes());
        assertTrue(first.matched());
        assertEquals(7, first.remainingCount());

        var replay = OtpBackupRecoveryCodes.verifyAndConsume(target, first.updatedStore());
        assertFalse(replay.matched());
        assertEquals(7, replay.remainingCount());
    }

    @Test
    void rejectsUnknownCodeWithoutMutatingRemainingCount() {
        var batch = OtpBackupRecoveryCodes.generateBatch(4, 4, 2);
        var res = OtpBackupRecoveryCodes.verifyAndConsume("ZZZZ-ZZZZ", batch.storedCodes());
        assertFalse(res.matched());
        assertEquals(4, res.remainingCount());
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> OtpBackupRecoveryCodes.generateBatch(0, 4, 2));
    }
}
