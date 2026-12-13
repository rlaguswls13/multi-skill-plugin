package com.msp.sys.tailf;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

/**
 * Configuration for {@link TailFLogFollower}.
 *
 * @param file         target log file to follow
 * @param fromEnd      if {@code true}, starts at current EOF (classic {@code tail -f});
 *                     if {@code false}, reads from offset 0
 * @param pollInterval polling interval used by background following
 * @param charset      character encoding used to decode lines
 */
public record TailFConfig(
        Path file,
        boolean fromEnd,
        Duration pollInterval,
        Charset charset
) {
    public static final Duration DEFAULT_POLL_INTERVAL = Duration.ofMillis(100);

    public TailFConfig {
        Objects.requireNonNull(file, "file must not be null");
        Objects.requireNonNull(pollInterval, "pollInterval must not be null");
        Objects.requireNonNull(charset, "charset must not be null");
        if (pollInterval.isZero() || pollInterval.isNegative()) {
            throw new IllegalArgumentException("pollInterval must be positive: " + pollInterval);
        }
    }

    public static TailFConfig fromStart(Path file) {
        return new TailFConfig(file, false, DEFAULT_POLL_INTERVAL, StandardCharsets.UTF_8);
    }

    public static TailFConfig fromEnd(Path file) {
        return new TailFConfig(file, true, DEFAULT_POLL_INTERVAL, StandardCharsets.UTF_8);
    }

    public static TailFConfig of(Path file, boolean fromEnd, Duration pollInterval) {
        return new TailFConfig(file, fromEnd, pollInterval, StandardCharsets.UTF_8);
    }
}
