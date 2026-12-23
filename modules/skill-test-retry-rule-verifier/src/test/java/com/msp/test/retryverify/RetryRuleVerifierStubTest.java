package com.msp.test.retryverify;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RetryRuleVerifierStubTest {

    @Test
    void failsExactNumberOfTimesThenSucceeds() {
        var stub = RetryRuleVerifierStub.failTimesThenReturn(2, "OK");
        assertThrows(IllegalStateException.class, stub::get);
        assertThrows(IllegalStateException.class, stub::get);
        assertEquals("OK", stub.get());
        assertEquals(3, stub.attempts());
    }

    @Test
    void resetRestartsFailureSequence() {
        var stub = RetryRuleVerifierStub.failTimesThenReturn(1, 99);
        assertThrows(IllegalStateException.class, stub::get);
        assertEquals(99, stub.get());
        stub.reset();
        assertEquals(0, stub.attempts());
        assertThrows(IllegalStateException.class, stub::get);
    }

    @Test
    void rejectsNegativeFailCount() {
        assertThrows(IllegalArgumentException.class, () -> RetryRuleVerifierStub.failTimesThenReturn(-1, "x"));
    }
}
