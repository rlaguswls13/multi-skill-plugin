package com.msp.msg.dlq;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Thread-safe Dead-Letter Queue (DLQ) classifier, filter, and delayed replay orchestrator.
 *
 * <p>Classifies incoming dead-letter messages via {@link FailureClassifier}, filters candidates by
 * category/topic/reason/age/retryCount via {@link DlqFilter}, and schedules delayed replays with
 * linear or exponential backoff and a max-retry guard.
 */
public final class DeadLetterReprocessor {

    private final Map<String, DeadLetterMessage> store = new LinkedHashMap<>();
    private final int maxRetries;
    private final Duration baseDelay;
    private final boolean exponentialBackoff;
    private final FailureClassifier classifier;
    private final Clock clock;

    private DeadLetterReprocessor(
            int maxRetries,
            Duration baseDelay,
            boolean exponentialBackoff,
            FailureClassifier classifier,
            Clock clock
    ) {
        this.maxRetries = maxRetries;
        this.baseDelay = baseDelay;
        this.exponentialBackoff = exponentialBackoff;
        this.classifier = classifier;
        this.clock = clock;
    }

    public static Builder builder() {
        return new Builder();
    }

    public synchronized DeadLetterMessage enqueue(
            String messageId,
            String originalTopic,
            String payload,
            String failureReason
    ) {
        return enqueue(messageId, originalTopic, payload, failureReason, Map.of(), Duration.ZERO);
    }

    public synchronized DeadLetterMessage enqueue(
            String messageId,
            String originalTopic,
            String payload,
            String failureReason,
            Map<String, String> headers,
            Duration initialDelay
    ) {
        Objects.requireNonNull(initialDelay, "initialDelay must not be null");
        if (initialDelay.isNegative()) {
            throw new IllegalArgumentException("initialDelay must not be negative");
        }
        Map<String, String> safeHeaders = headers == null ? Map.of() : headers;
        Instant now = clock.instant();
        FailureCategory category = Objects.requireNonNull(
                classifier.classify(failureReason, safeHeaders), "classifier returned null category");
        DeadLetterMessage msg = new DeadLetterMessage(
                messageId,
                originalTopic,
                payload,
                failureReason,
                category,
                0,
                now,
                now.plus(initialDelay),
                safeHeaders
        );
        store.put(messageId, msg);
        return msg;
    }

    public synchronized List<DeadLetterMessage> filter(DlqFilter filter) {
        Objects.requireNonNull(filter, "filter must not be null");
        Instant now = clock.instant();
        List<DeadLetterMessage> matched = new ArrayList<>();
        for (DeadLetterMessage msg : store.values()) {
            if (filter.matches(msg, now)) {
                matched.add(msg);
            }
        }
        return List.copyOf(matched);
    }

    public synchronized Map<FailureCategory, Long> countByCategory() {
        Map<FailureCategory, Long> counts = new LinkedHashMap<>();
        for (DeadLetterMessage msg : store.values()) {
            counts.merge(msg.category(), 1L, Long::sum);
        }
        return counts;
    }

    /**
     * Replays all messages matching {@code filter} whose {@code nextEligibleAt <= now} and
     * {@code retryCount < maxRetries}.
     *
     * <p>Messages for which {@code replayHandler.test(msg)} returns {@code true} are removed from the DLQ.
     * Failed or throwing replays increment {@code retryCount} and schedule the next eligible instant.
     */
    public synchronized ReplayReport replay(DlqFilter filter, Predicate<DeadLetterMessage> replayHandler) {
        Objects.requireNonNull(filter, "filter must not be null");
        Objects.requireNonNull(replayHandler, "replayHandler must not be null");

        Instant now = clock.instant();
        int examined = store.size();
        int matched = 0;
        int skippedNotDue = 0;
        int skippedMaxRetries = 0;
        List<String> succeededIds = new ArrayList<>();
        List<String> failedIds = new ArrayList<>();
        List<String> exhaustedIds = new ArrayList<>();

        List<DeadLetterMessage> snapshot = new ArrayList<>(store.values());
        for (DeadLetterMessage msg : snapshot) {
            if (!filter.matches(msg, now)) {
                continue;
            }
            matched++;
            if (msg.retryCount() >= maxRetries) {
                skippedMaxRetries++;
                exhaustedIds.add(msg.messageId());
                continue;
            }
            if (now.isBefore(msg.nextEligibleAt())) {
                skippedNotDue++;
                continue;
            }

            boolean success;
            String updatedReason = msg.failureReason();
            try {
                success = replayHandler.test(msg);
            } catch (RuntimeException ex) {
                success = false;
                if (ex.getMessage() != null && !ex.getMessage().isBlank()) {
                    updatedReason = ex.getMessage();
                }
            }

            if (success) {
                store.remove(msg.messageId());
                succeededIds.add(msg.messageId());
            } else {
                int nextRetryCount = msg.retryCount() + 1;
                Duration delay = computeDelay(nextRetryCount);
                FailureCategory nextCategory = classifier.classify(updatedReason, msg.headers());
                DeadLetterMessage updated = msg.withNextRetry(
                        nextRetryCount,
                        now.plus(delay),
                        updatedReason,
                        nextCategory
                );
                store.put(msg.messageId(), updated);
                failedIds.add(msg.messageId());
            }
        }

        return new ReplayReport(
                examined,
                matched,
                succeededIds.size(),
                failedIds.size(),
                skippedNotDue,
                skippedMaxRetries,
                succeededIds,
                failedIds,
                exhaustedIds
        );
    }

    public synchronized int purgeExhausted() {
        List<String> toRemove = new ArrayList<>();
        for (DeadLetterMessage msg : store.values()) {
            if (msg.retryCount() >= maxRetries) {
                toRemove.add(msg.messageId());
            }
        }
        toRemove.forEach(store::remove);
        return toRemove.size();
    }

    public synchronized Optional<DeadLetterMessage> findById(String messageId) {
        return Optional.ofNullable(store.get(messageId));
    }

    public synchronized List<DeadLetterMessage> snapshot() {
        return List.copyOf(store.values());
    }

    public synchronized int size() {
        return store.size();
    }

    private Duration computeDelay(int attempt) {
        if (baseDelay.isZero()) {
            return Duration.ZERO;
        }
        if (!exponentialBackoff) {
            return baseDelay;
        }
        long multiplier = 1L << Math.min(attempt - 1, 20);
        return baseDelay.multipliedBy(multiplier);
    }

    public static final class Builder {
        private int maxRetries = 3;
        private Duration baseDelay = Duration.ofSeconds(10);
        private boolean exponentialBackoff = true;
        private FailureClassifier classifier = FailureClassifier.defaultClassifier();
        private Clock clock = Clock.systemUTC();

        private Builder() {
        }

        public Builder maxRetries(int maxRetries) {
            if (maxRetries < 1) {
                throw new IllegalArgumentException("maxRetries must be >= 1");
            }
            this.maxRetries = maxRetries;
            return this;
        }

        public Builder baseDelay(Duration baseDelay) {
            Objects.requireNonNull(baseDelay, "baseDelay must not be null");
            if (baseDelay.isNegative()) {
                throw new IllegalArgumentException("baseDelay must not be negative");
            }
            this.baseDelay = baseDelay;
            return this;
        }

        public Builder exponentialBackoff(boolean exponentialBackoff) {
            this.exponentialBackoff = exponentialBackoff;
            return this;
        }

        public Builder classifier(FailureClassifier classifier) {
            this.classifier = Objects.requireNonNull(classifier, "classifier must not be null");
            return this;
        }

        public Builder clock(Clock clock) {
            this.clock = Objects.requireNonNull(clock, "clock must not be null");
            return this;
        }

        public DeadLetterReprocessor build() {
            return new DeadLetterReprocessor(maxRetries, baseDelay, exponentialBackoff, classifier, clock);
        }
    }
}
