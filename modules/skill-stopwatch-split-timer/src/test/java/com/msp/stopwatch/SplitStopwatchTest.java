package com.msp.stopwatch;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SplitStopwatchTest {

    @Test
    @DisplayName("Record split laps and verify cumulative and relative timings")
    void testSplitLapTimings() throws InterruptedException {
        SplitStopwatch sw = SplitStopwatch.start("OrderCheckoutPipeline");

        Thread.sleep(20);
        SplitLap lap1 = sw.split("ValidateInventory");

        Thread.sleep(30);
        SplitLap lap2 = sw.split("ChargePaymentGateway");

        Thread.sleep(10);
        SplitLap lap3 = sw.split("SendNotificationSms");

        sw.stop();

        assertFalse(sw.isRunning());
        assertEquals("OrderCheckoutPipeline", sw.getTaskName());

        List<SplitLap> laps = sw.getLaps();
        assertEquals(3, laps.size());

        assertTrue(lap1.lapMillis() >= 15.0);
        assertTrue(lap2.lapMillis() >= 25.0);
        assertTrue(lap3.lapMillis() >= 8.0);

        assertTrue(lap2.cumulativeMillis() > lap1.cumulativeMillis());
        assertTrue(lap3.cumulativeMillis() > lap2.cumulativeMillis());

        // Verify pretty print output formatting
        String report = sw.prettyPrint();
        assertNotNull(report);
        assertTrue(report.contains("OrderCheckoutPipeline"));
        assertTrue(report.contains("ValidateInventory"));
        assertTrue(report.contains("ChargePaymentGateway"));
        assertTrue(report.contains("SendNotificationSms"));
    }

    @Test
    @DisplayName("Reject null task name and enforce valid lifecycle state transitions")
    void testInvalidStateTransitionsAndNullTaskName() {
        assertThrows(NullPointerException.class, () -> new SplitStopwatch(null));
        assertThrows(NullPointerException.class, () -> SplitStopwatch.start(null));

        SplitStopwatch sw = new SplitStopwatch("IdleTask");
        assertFalse(sw.isRunning());
        assertThrows(IllegalStateException.class, () -> sw.split("BeforeStart"));

        // Stopping when not running is a safe no-op
        assertDoesNotThrow(sw::stop);

        sw.start();
        assertTrue(sw.isRunning());
        assertThrows(IllegalStateException.class, sw::start);

        sw.stop();
        assertFalse(sw.isRunning());
        assertThrows(IllegalStateException.class, () -> sw.split("AfterStop"));
    }

    @Test
    @DisplayName("Restarting stopwatch clears previous laps and starts a fresh run")
    void testRestartResetsPreviousLaps() {
        SplitStopwatch sw = SplitStopwatch.start("BatchJob");
        sw.split("Step1");
        sw.split("Step2");
        sw.stop();
        assertEquals(2, sw.getLaps().size());

        sw.start();
        assertTrue(sw.isRunning());
        assertTrue(sw.getLaps().isEmpty());
        sw.split("FreshStep");
        sw.stop();
        assertEquals(1, sw.getLaps().size());
        assertEquals("FreshStep", sw.getLaps().get(0).name());
    }

    @Test
    @DisplayName("Validate SplitLap record invariants, unit conversions, and percentage boundary values")
    void testSplitLapRecordValidationAndPercentage() {
        assertThrows(NullPointerException.class, () -> new SplitLap(null, 100L, 100L));

        SplitLap lap = new SplitLap("QueryDB", 2_500_000L, 10_000_000L);
        assertEquals(2.5, lap.lapMillis(), 0.0001);
        assertEquals(10.0, lap.cumulativeMillis(), 0.0001);
        assertEquals(25.0, lap.percentage(10_000_000L), 0.0001);
        assertEquals(0.0, lap.percentage(0L), 0.0001);
        assertEquals(0.0, lap.percentage(-500L), 0.0001);
    }

    @Test
    @DisplayName("Truncate long lap names in prettyPrint and keep getLaps unmodifiable")
    void testPrettyPrintTruncationAndUnmodifiableLaps() {
        SplitStopwatch sw = SplitStopwatch.start("ReportTask");
        String longName = "VeryLongStepNameExceedingTwentyFiveChars";
        sw.split(longName);
        sw.stop();

        String report = sw.prettyPrint();
        assertTrue(report.contains("VeryLongStepNameExceed..."));
        assertFalse(report.contains(longName));
        assertEquals(report, sw.toString());

        assertThrows(UnsupportedOperationException.class, () -> sw.getLaps().clear());
    }

    @Test
    @DisplayName("Report non-negative duration while running and stable duration after stop")
    void testRunningAndStoppedDuration() throws InterruptedException {
        SplitStopwatch sw = SplitStopwatch.start("DurationCheck");
        Thread.sleep(5);
        long runningNanos = sw.getTotalDurationNanos();
        assertTrue(runningNanos > 0);
        assertTrue(sw.getTotalDurationMillis() > 0.0);

        sw.stop();
        long stoppedNanosFirst = sw.getTotalDurationNanos();
        Thread.sleep(5);
        long stoppedNanosSecond = sw.getTotalDurationNanos();
        assertEquals(stoppedNanosFirst, stoppedNanosSecond);
    }
}
