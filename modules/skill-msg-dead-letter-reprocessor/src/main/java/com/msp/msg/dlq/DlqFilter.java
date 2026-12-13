package com.msp.msg.dlq;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Composable filter predicate for selecting dead-letter messages by category, topic, reason substring, age, and retry count.
 */
public final class DlqFilter {

    private final Set<FailureCategory> categories;
    private final Set<String> topics;
    private final String reasonContains;
    private final Duration minAge;
    private final Duration maxAge;
    private final Integer maxRetryCount;

    private DlqFilter(
            Set<FailureCategory> categories,
            Set<String> topics,
            String reasonContains,
            Duration minAge,
            Duration maxAge,
            Integer maxRetryCount
    ) {
        this.categories = Collections.unmodifiableSet(new LinkedHashSet<>(categories));
        this.topics = Collections.unmodifiableSet(new LinkedHashSet<>(topics));
        this.reasonContains = reasonContains;
        this.minAge = minAge;
        this.maxAge = maxAge;
        this.maxRetryCount = maxRetryCount;
    }

    public static DlqFilter all() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean matches(DeadLetterMessage message, Instant now) {
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(now, "now must not be null");

        if (!categories.isEmpty() && !categories.contains(message.category())) {
            return false;
        }
        if (!topics.isEmpty() && !topics.contains(message.originalTopic())) {
            return false;
        }
        if (reasonContains != null && !reasonContains.isEmpty()) {
            if (!message.failureReason().toLowerCase(Locale.ROOT).contains(reasonContains.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        Duration age = Duration.between(message.failedAt(), now);
        if (minAge != null && age.compareTo(minAge) < 0) {
            return false;
        }
        if (maxAge != null && age.compareTo(maxAge) > 0) {
            return false;
        }
        if (maxRetryCount != null && message.retryCount() > maxRetryCount) {
            return false;
        }
        return true;
    }

    public static final class Builder {
        private final Set<FailureCategory> categories = new LinkedHashSet<>();
        private final Set<String> topics = new LinkedHashSet<>();
        private String reasonContains;
        private Duration minAge;
        private Duration maxAge;
        private Integer maxRetryCount;

        private Builder() {
        }

        public Builder category(FailureCategory category) {
            this.categories.add(Objects.requireNonNull(category, "category must not be null"));
            return this;
        }

        public Builder categories(FailureCategory... categories) {
            for (FailureCategory c : categories) {
                category(c);
            }
            return this;
        }

        public Builder topic(String topic) {
            if (topic == null || topic.isBlank()) {
                throw new IllegalArgumentException("topic must not be blank");
            }
            this.topics.add(topic);
            return this;
        }

        public Builder reasonContains(String substring) {
            this.reasonContains = Objects.requireNonNull(substring, "substring must not be null");
            return this;
        }

        public Builder minAge(Duration minAge) {
            Objects.requireNonNull(minAge, "minAge must not be null");
            if (minAge.isNegative()) {
                throw new IllegalArgumentException("minAge must not be negative");
            }
            this.minAge = minAge;
            return this;
        }

        public Builder maxAge(Duration maxAge) {
            Objects.requireNonNull(maxAge, "maxAge must not be null");
            if (maxAge.isNegative()) {
                throw new IllegalArgumentException("maxAge must not be negative");
            }
            this.maxAge = maxAge;
            return this;
        }

        public Builder maxRetryCount(int maxRetryCount) {
            if (maxRetryCount < 0) {
                throw new IllegalArgumentException("maxRetryCount must be >= 0");
            }
            this.maxRetryCount = maxRetryCount;
            return this;
        }

        public DlqFilter build() {
            if (minAge != null && maxAge != null && minAge.compareTo(maxAge) > 0) {
                throw new IllegalArgumentException("minAge must not exceed maxAge");
            }
            return new DlqFilter(categories, topics, reasonContains, minAge, maxAge, maxRetryCount);
        }
    }
}
