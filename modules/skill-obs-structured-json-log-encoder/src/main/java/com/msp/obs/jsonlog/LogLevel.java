package com.msp.obs.jsonlog;

/**
 * Standard log severity levels with schema-specific mappings.
 */
public enum LogLevel {
    TRACE("TRACE", "DEBUG", "trace"),
    DEBUG("DEBUG", "DEBUG", "debug"),
    INFO("INFO", "INFO", "info"),
    WARN("WARN", "WARNING", "warn"),
    ERROR("ERROR", "ERROR", "error"),
    FATAL("FATAL", "CRITICAL", "fatal");

    private final String ecsLevel;
    private final String gcpSeverity;
    private final String datadogStatus;

    LogLevel(String ecsLevel, String gcpSeverity, String datadogStatus) {
        this.ecsLevel = ecsLevel;
        this.gcpSeverity = gcpSeverity;
        this.datadogStatus = datadogStatus;
    }

    public String ecsLevel() {
        return ecsLevel;
    }

    public String gcpSeverity() {
        return gcpSeverity;
    }

    public String datadogStatus() {
        return datadogStatus;
    }
}
