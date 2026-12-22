package com.msp.test.logspy;

import org.junit.jupiter.api.Test;

import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class LogCaptureAppenderSpyTest {

    @Test
    void capturesLevelsAndMessagesAndDetachesOnClose() {
        Logger logger = Logger.getLogger("test.logspy.demo");
        try (var spy = LogCaptureAppenderSpy.attach(logger)) {
            logger.info("Order created #101");
            logger.warning("Slow query detected");
            logger.log(Level.SEVERE, "Disk full", new RuntimeException("ENOSPC"));

            assertEquals(3, spy.records().size());
            assertTrue(spy.contains(Level.INFO, "#101"));
            assertTrue(spy.contains(Level.WARNING, "Slow query"));
            assertEquals(1L, spy.countAtLevel(Level.SEVERE));
            assertNotNull(spy.records().get(2).thrown());
        }
        // After close, no handler remains attached
        assertEquals(0, logger.getHandlers().length);
    }

    @Test
    void clearEmptiesCapturedBuffer() {
        try (var spy = LogCaptureAppenderSpy.attach("test.logspy.clear")) {
            Logger.getLogger("test.logspy.clear").info("hello");
            assertEquals(1, spy.records().size());
            spy.clear();
            assertTrue(spy.records().isEmpty());
        }
    }

    @Test
    void rejectsNullLogger() {
        assertThrows(NullPointerException.class, () -> LogCaptureAppenderSpy.attach((Logger) null));
    }
}
