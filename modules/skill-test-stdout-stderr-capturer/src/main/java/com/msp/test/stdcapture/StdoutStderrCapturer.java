package com.msp.test.stdcapture;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Synchronized test utility capturing {@link System#out} and {@link System#err} safely
 * into UTF-8 strings and restoring the original streams even when the action throws.
 */
public final class StdoutStderrCapturer {

    public record CapturedOutput(String stdout, String stderr) {}

    private static final Object LOCK = new Object();

    private StdoutStderrCapturer() {}

    public static CapturedOutput capture(Runnable action) {
        Objects.requireNonNull(action, "action cannot be null");
        synchronized (LOCK) {
            PrintStream origOut = System.out;
            PrintStream origErr = System.err;
            ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
            ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
            try (PrintStream psOut = new PrintStream(outBuf, true, StandardCharsets.UTF_8);
                 PrintStream psErr = new PrintStream(errBuf, true, StandardCharsets.UTF_8)) {
                System.setOut(psOut);
                System.setErr(psErr);
                action.run();
                psOut.flush();
                psErr.flush();
            } finally {
                System.setOut(origOut);
                System.setErr(origErr);
            }
            return new CapturedOutput(
                    outBuf.toString(StandardCharsets.UTF_8),
                    errBuf.toString(StandardCharsets.UTF_8));
        }
    }
}
