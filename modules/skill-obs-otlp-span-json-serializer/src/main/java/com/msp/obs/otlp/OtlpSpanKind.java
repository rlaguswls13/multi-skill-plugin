package com.msp.obs.otlp;

/**
 * OpenTelemetry OTLP SpanKind numeric codes.
 */
public enum OtlpSpanKind {
    UNSPECIFIED(0),
    INTERNAL(1),
    SERVER(2),
    CLIENT(3),
    PRODUCER(4),
    CONSUMER(5);

    private final int code;

    OtlpSpanKind(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }
}
