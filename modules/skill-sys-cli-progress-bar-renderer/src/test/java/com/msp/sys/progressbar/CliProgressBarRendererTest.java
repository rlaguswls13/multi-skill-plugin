package com.msp.sys.progressbar;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class CliProgressBarRendererTest {

    @Test
    void rendersHalfwayProgressBarWithEta() {
        String line = CliProgressBarRenderer.renderBar(50, 100, 20, Duration.ofSeconds(10));
        assertEquals("[##########----------]  50.0% (50/100) ETA 00:10", line);
    }

    @Test
    void rendersCompletedBarAndCyclesSpinnerFrames() {
        String done = CliProgressBarRenderer.renderBar(10, 10, 10, Duration.ofSeconds(5));
        assertTrue(done.contains("[##########] 100.0%"));
        assertTrue(done.endsWith("ETA 00:00"));
        assertEquals("|", CliProgressBarRenderer.spinnerFrame(0, false));
        assertEquals("/", CliProgressBarRenderer.spinnerFrame(1, false));
        assertEquals("⠋", CliProgressBarRenderer.spinnerFrame(10, true));
    }

    @Test
    void rejectsNonPositiveTotalOrWidth() {
        assertThrows(IllegalArgumentException.class,
                () -> CliProgressBarRenderer.renderBar(0, 0, 10, Duration.ZERO));
    }
}
