package com.msp.test.stdcapture;

import org.junit.jupiter.api.Test;

import java.io.PrintStream;

import static org.junit.jupiter.api.Assertions.*;

class StdoutStderrCapturerTest {

    @Test
    void capturesBothStdoutAndStderrCleanly() {
        var out = StdoutStderrCapturer.capture(() -> {
            System.out.print("hello-out");
            System.err.print("hello-err");
        });
        assertEquals("hello-out", out.stdout());
        assertEquals("hello-err", out.stderr());
    }

    @Test
    void restoresOriginalStreamsEvenWhenActionThrows() {
        PrintStream beforeOut = System.out;
        PrintStream beforeErr = System.err;
        assertThrows(IllegalStateException.class, () -> StdoutStderrCapturer.capture(() -> {
            throw new IllegalStateException("boom");
        }));
        assertSame(beforeOut, System.out);
        assertSame(beforeErr, System.err);
    }

    @Test
    void rejectsNullAction() {
        assertThrows(NullPointerException.class, () -> StdoutStderrCapturer.capture(null));
    }
}
