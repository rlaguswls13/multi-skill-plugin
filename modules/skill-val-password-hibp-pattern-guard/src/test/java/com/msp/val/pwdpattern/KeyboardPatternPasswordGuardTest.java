package com.msp.val.pwdpattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KeyboardPatternPasswordGuardTest {

    @Test
    void detectsQwertyNumericAndRepeatedWeakPatterns() {
        assertFalse(KeyboardPatternPasswordGuard.check("myQwerty99", 4).safe());
        assertFalse(KeyboardPatternPasswordGuard.check("pass4321!", 4).safe());
        assertFalse(KeyboardPatternPasswordGuard.check("xaaaa99", 4).safe());
    }

    @Test
    void acceptsNonSequentialPassphrase() {
        var res = KeyboardPatternPasswordGuard.check("K9#mP2!vL7@nQ", 4);
        assertTrue(res.safe());
        assertTrue(res.detectedPatterns().isEmpty());
    }

    @Test
    void rejectsTooSmallMinSequenceLen() {
        assertThrows(IllegalArgumentException.class, () -> KeyboardPatternPasswordGuard.check("abc", 2));
    }
}
