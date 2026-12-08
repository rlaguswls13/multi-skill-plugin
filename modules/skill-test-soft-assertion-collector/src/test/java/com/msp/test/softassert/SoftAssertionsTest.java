package com.msp.test.softassert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SoftAssertionsTest {

    @Test
    void assertAllSucceedsWhenAllChecksPass() {
        SoftAssertions softly = new SoftAssertions();
        softly.assertEquals(200, 200, "HTTP status")
                .assertNotEquals("error", "ok")
                .assertTrue(true)
                .assertFalse(false)
                .assertNotNull("payload")
                .assertNull(null);

        IllegalStateException caught = softly.assertThrows(IllegalStateException.class, () -> {
            throw new IllegalStateException("expected");
        });

        assertNotNull(caught);
        assertEquals("expected", caught.getMessage());
        assertFalse(softly.hasFailures());
        assertDoesNotThrow(softly::assertAll);
    }

    @Test
    void collectsMultipleFailuresWithoutAbortingEarly() {
        SoftAssertions softly = new SoftAssertions();
        softly.assertEquals("ACTIVE", "PENDING", "order status")
                .assertTrue(false, "payment verified")
                .assertNotNull(null, "receiptId")
                .assertNull("unexpected-error", "errorField");

        assertEquals(4, softly.failureCount());
        MultipleAssertionError error = assertThrows(MultipleAssertionError.class, softly::assertAll);
        assertEquals(4, error.getFailureCount());
        assertEquals(4, error.getFailures().size());
        assertTrue(error.getMessage().contains("4 failures"));
        assertTrue(error.getMessage().contains("order status"));
        assertTrue(error.getMessage().contains("receiptId"));
    }

    @Test
    void assertThrowsRecordsFailureWhenNothingThrown() {
        SoftAssertions softly = new SoftAssertions();
        IllegalArgumentException caught = softly.assertThrows(
                IllegalArgumentException.class,
                () -> { /* no exception */ },
                "should reject negative amount"
        );

        assertNull(caught);
        assertEquals(1, softly.failureCount());
        MultipleAssertionError error = assertThrows(MultipleAssertionError.class, softly::assertAll);
        assertTrue(error.getMessage().contains("nothing was thrown"));
        assertTrue(error.getMessage().contains("should reject negative amount"));
    }

    @Test
    void assertThrowsRecordsFailureAndCauseWhenWrongExceptionTypeThrown() {
        SoftAssertions softly = new SoftAssertions();
        IllegalArgumentException caught = softly.assertThrows(
                IllegalArgumentException.class,
                () -> {
                    throw new IllegalStateException("wrong type");
                }
        );

        assertNull(caught);
        MultipleAssertionError error = assertThrows(MultipleAssertionError.class, softly::assertAll);
        assertEquals(1, error.getFailureCount());
        assertInstanceOf(IllegalStateException.class, error.getFailures().get(0).cause());
        assertEquals(1, error.getSuppressed().length);
    }

    @Test
    void assertSoftlyAutomaticallyCallsAssertAll() {
        MultipleAssertionError error = assertThrows(MultipleAssertionError.class, () ->
                SoftAssertions.assertSoftly(s -> {
                    s.assertEquals(1, 2, "first");
                    s.fail("explicit check failed");
                })
        );

        assertEquals(2, error.getFailureCount());
        assertEquals("assertEquals", error.getFailures().get(0).label());
        assertEquals("fail", error.getFailures().get(1).label());
    }

    @Test
    void clearResetsRecordedFailures() {
        SoftAssertions softly = new SoftAssertions();
        softly.assertTrue(false);
        assertTrue(softly.hasFailures());

        softly.clear();
        assertFalse(softly.hasFailures());
        assertEquals(0, softly.failureCount());
        assertDoesNotThrow(softly::assertAll);
    }

    @Test
    void assertThrowsValidatesNonNullArguments() {
        SoftAssertions softly = new SoftAssertions();
        assertThrows(NullPointerException.class, () -> softly.assertThrows(null, () -> {}));
        assertThrows(NullPointerException.class, () -> softly.assertThrows(RuntimeException.class, null));
        assertThrows(NullPointerException.class, () -> SoftAssertions.assertSoftly(null));
    }
}
