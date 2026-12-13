package com.msp.msg.dlq;

import java.util.Locale;
import java.util.Map;

/**
 * Classifies dead-letter failure reasons and headers into a {@link FailureCategory}.
 */
@FunctionalInterface
public interface FailureClassifier {

    FailureCategory classify(String failureReason, Map<String, String> headers);

    /**
     * Built-in deterministic rule-based classifier covering common broker/consumer failure patterns.
     */
    static FailureClassifier defaultClassifier() {
        return (reason, headers) -> {
            String normalized = reason == null ? "" : reason.toLowerCase(Locale.ROOT);
            if (normalized.contains("poison") || normalized.contains("corrupt")) {
                return FailureCategory.POISON_PILL;
            }
            if (normalized.contains("timeout") || normalized.contains("timed out")) {
                return FailureCategory.TIMEOUT;
            }
            if (normalized.contains("503") || normalized.contains("unavailable") || normalized.contains("circuit")) {
                return FailureCategory.DOWNSTREAM_UNAVAILABLE;
            }
            if (normalized.contains("connection") || normalized.contains("socket") || normalized.contains("network")
                    || normalized.contains("reset by peer")) {
                return FailureCategory.TRANSIENT_NETWORK;
            }
            if (normalized.contains("deserializ") || normalized.contains("json") || normalized.contains("parse")
                    || normalized.contains("schema")) {
                return FailureCategory.DESERIALIZATION_ERROR;
            }
            if (normalized.contains("validat") || normalized.contains("invalid") || normalized.contains("constraint")) {
                return FailureCategory.VALIDATION_ERROR;
            }
            return FailureCategory.UNKNOWN;
        };
    }
}
