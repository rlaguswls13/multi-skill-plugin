package com.msp.obs.otlp;

import java.util.Objects;

/**
 * OpenTelemetry OTLP Span Status.
 */
public record OtlpStatus(OtlpStatusCode code, String message) {

    public OtlpStatus {
        Objects.requireNonNull(code, "status code must not be null");
        message = (message == null) ? "" : message;
    }

    public static OtlpStatus unset() {
        return new OtlpStatus(OtlpStatusCode.UNSET, "");
    }

    public static OtlpStatus ok() {
        return new OtlpStatus(OtlpStatusCode.OK, "");
    }

    public static OtlpStatus error(String message) {
        return new OtlpStatus(OtlpStatusCode.ERROR, message);
    }
}
