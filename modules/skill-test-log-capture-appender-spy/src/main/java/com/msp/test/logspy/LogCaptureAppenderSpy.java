package com.msp.test.logspy;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * {@link AutoCloseable} {@code java.util.logging} spy handler that captures log records
 * during test execution and provides fluent query/assertion helpers.
 */
public final class LogCaptureAppenderSpy extends Handler implements AutoCloseable {

    public record CapturedLog(Level level, String loggerName, String message, Throwable thrown) {}

    private final Logger targetLogger;
    private final Level previousLevel;
    private final boolean previousUseParentHandlers;
    private final List<CapturedLog> records = new CopyOnWriteArrayList<>();

    private LogCaptureAppenderSpy(Logger targetLogger, Level captureLevel) {
        this.targetLogger = Objects.requireNonNull(targetLogger, "targetLogger cannot be null");
        this.previousLevel = targetLogger.getLevel();
        this.previousUseParentHandlers = targetLogger.getUseParentHandlers();
        setLevel(captureLevel);
        targetLogger.setUseParentHandlers(false);
        targetLogger.setLevel(captureLevel);
        targetLogger.addHandler(this);
    }

    public static LogCaptureAppenderSpy attach(Logger logger) {
        return new LogCaptureAppenderSpy(logger, Level.ALL);
    }

    public static LogCaptureAppenderSpy attach(String loggerName) {
        return attach(Logger.getLogger(loggerName));
    }

    @Override
    public void publish(LogRecord record) {
        if (record != null && isLoggable(record)) {
            records.add(new CapturedLog(record.getLevel(), record.getLoggerName(), record.getMessage(), record.getThrown()));
        }
    }

    @Override
    public void flush() {}

    @Override
    public void close() {
        targetLogger.removeHandler(this);
        targetLogger.setLevel(previousLevel);
        targetLogger.setUseParentHandlers(previousUseParentHandlers);
    }

    public List<CapturedLog> records() {
        return List.copyOf(records);
    }

    public boolean contains(Level level, String messageSubstring) {
        return records.stream().anyMatch(r -> r.level().equals(level)
                && r.message() != null && r.message().contains(messageSubstring));
    }

    public long countAtLevel(Level level) {
        return records.stream().filter(r -> r.level().equals(level)).count();
    }

    public void clear() {
        records.clear();
    }
}
