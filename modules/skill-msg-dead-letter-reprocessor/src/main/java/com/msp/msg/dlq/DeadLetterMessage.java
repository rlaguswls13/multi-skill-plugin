package com.msp.msg.dlq;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable dead-letter message record with failure classification and replay scheduling metadata.
 */
public record DeadLetterMessage(
        String messageId,
        String originalTopic,
        String payload,
        String failureReason,
        FailureCategory category,
        int retryCount,
        Instant failedAt,
        Instant nextEligibleAt,
        Map<String, String> headers
) {
    public DeadLetterMessage {
        if (messageId == null || messageId.isBlank()) {
            throw new IllegalArgumentException("messageId must not be blank");
        }
        if (originalTopic == null || originalTopic.isBlank()) {
            throw new IllegalArgumentException("originalTopic must not be blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");
        if (failureReason == null || failureReason.isBlank()) {
            throw new IllegalArgumentException("failureReason must not be blank");
        }
        Objects.requireNonNull(category, "category must not be null");
        if (retryCount < 0) {
            throw new IllegalArgumentException("retryCount must be >= 0");
        }
        Objects.requireNonNull(failedAt, "failedAt must not be null");
        Objects.requireNonNull(nextEligibleAt, "nextEligibleAt must not be null");
        Map<String, String> copy = new LinkedHashMap<>();
        if (headers != null) {
            copy.putAll(headers);
        }
        headers = Collections.unmodifiableMap(copy);
    }

    public DeadLetterMessage withNextRetry(
            int newRetryCount,
            Instant newNextEligibleAt,
            String newFailureReason,
            FailureCategory newCategory
    ) {
        return new DeadLetterMessage(
                messageId,
                originalTopic,
                payload,
                newFailureReason,
                newCategory,
                newRetryCount,
                failedAt,
                newNextEligibleAt,
                headers
        );
    }
}
