package com.msp.obs.jsonlog;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable structured log event payload with deterministic MDC ordering.
 */
public final class LogRecord {

    private final Instant timestamp;
    private final LogLevel level;
    private final String loggerName;
    private final String threadName;
    private final String serviceName;
    private final String message;
    private final Map<String, String> mdc;
    private final Throwable throwable;

    private LogRecord(Builder builder) {
        this.timestamp = Objects.requireNonNull(builder.timestamp, "timestamp must not be null");
        this.level = Objects.requireNonNull(builder.level, "level must not be null");
        this.loggerName = builder.loggerName;
        this.threadName = builder.threadName;
        this.serviceName = builder.serviceName;
        this.message = builder.message == null ? "" : builder.message;
        this.mdc = builder.mdc.isEmpty()
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(builder.mdc));
        this.throwable = builder.throwable;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Instant timestamp() {
        return timestamp;
    }

    public LogLevel level() {
        return level;
    }

    public String loggerName() {
        return loggerName;
    }

    public String threadName() {
        return threadName;
    }

    public String serviceName() {
        return serviceName;
    }

    public String message() {
        return message;
    }

    public Map<String, String> mdc() {
        return mdc;
    }

    public Throwable throwable() {
        return throwable;
    }

    public static final class Builder {
        private Instant timestamp = Instant.now();
        private LogLevel level = LogLevel.INFO;
        private String loggerName;
        private String threadName;
        private String serviceName;
        private String message = "";
        private final Map<String, String> mdc = new LinkedHashMap<>();
        private Throwable throwable;

        private Builder() {
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder level(LogLevel level) {
            this.level = level;
            return this;
        }

        public Builder loggerName(String loggerName) {
            this.loggerName = loggerName;
            return this;
        }

        public Builder threadName(String threadName) {
            this.threadName = threadName;
            return this;
        }

        public Builder serviceName(String serviceName) {
            this.serviceName = serviceName;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public Builder mdc(String key, String value) {
            Objects.requireNonNull(key, "mdc key must not be null");
            if (value != null) {
                this.mdc.put(key, value);
            }
            return this;
        }

        public Builder mdc(Map<String, String> entries) {
            if (entries != null) {
                for (Map.Entry<String, String> entry : entries.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        this.mdc.put(entry.getKey(), entry.getValue());
                    }
                }
            }
            return this;
        }

        public Builder throwable(Throwable throwable) {
            this.throwable = throwable;
            return this;
        }

        public LogRecord build() {
            return new LogRecord(this);
        }
    }
}
