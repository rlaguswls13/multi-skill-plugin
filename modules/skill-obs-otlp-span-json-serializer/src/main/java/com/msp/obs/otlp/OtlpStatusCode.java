package com.msp.obs.otlp;

/**
 * OpenTelemetry OTLP StatusCode numeric codes.
 */
public enum OtlpStatusCode {
    UNSET(0),
    OK(1),
    ERROR(2);

    private final int code;

    OtlpStatusCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }
}
