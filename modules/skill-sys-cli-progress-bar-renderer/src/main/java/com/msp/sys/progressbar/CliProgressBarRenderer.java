package com.msp.sys.progressbar;

import java.time.Duration;
import java.util.Locale;

/**
 * Pure Java terminal progress bar, spinner frame, percentage, and ETA renderer.
 */
public final class CliProgressBarRenderer {

    private static final String[] ASCII_SPINNER = {"|", "/", "-", "\\"};
    private static final String[] BRAILLE_SPINNER = {"⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏"};

    private CliProgressBarRenderer() {}

    public static String renderBar(long current, long total, int barWidth, Duration elapsed) {
        if (total <= 0 || barWidth <= 0) {
            throw new IllegalArgumentException("total and barWidth must be positive");
        }
        long clamped = Math.max(0L, Math.min(current, total));
        double ratio = (double) clamped / total;
        int filled = (int) Math.round(ratio * barWidth);
        String bar = "#".repeat(filled) + "-".repeat(barWidth - filled);
        String pct = String.format(Locale.ROOT, "%5.1f%%", ratio * 100.0);
        String eta = formatEta(clamped, total, elapsed);
        return "[" + bar + "] " + pct + " (" + clamped + "/" + total + ") ETA " + eta;
    }

    public static String spinnerFrame(long tick, boolean unicode) {
        String[] frames = unicode ? BRAILLE_SPINNER : ASCII_SPINNER;
        return frames[(int) Math.floorMod(tick, frames.length)];
    }

    private static String formatEta(long current, long total, Duration elapsed) {
        if (current <= 0 || elapsed == null || elapsed.isZero() || elapsed.isNegative()) {
            return "--:--";
        }
        if (current >= total) {
            return "00:00";
        }
        double msPerItem = (double) elapsed.toMillis() / current;
        long remainingSec = Math.round((msPerItem * (total - current)) / 1000.0);
        long mins = remainingSec / 60;
        long secs = remainingSec % 60;
        return String.format(Locale.ROOT, "%02d:%02d", mins, secs);
    }
}
