package com.msp.cloud.configschema;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Schema constraint rule for a single configuration key.
 */
public record ConfigKeyRule(
        String key,
        ConfigValueType type,
        boolean required,
        Long min,
        Long max,
        Set<String> allowedValues,
        String description) {

    public ConfigKeyRule {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        Objects.requireNonNull(type, "type must not be null");
        if (min != null && max != null && min > max) {
            throw new IllegalArgumentException("min (" + min + ") must not exceed max (" + max + ") for key: " + key);
        }
        if ((min != null || max != null) && type != ConfigValueType.INT && type != ConfigValueType.LONG) {
            throw new IllegalArgumentException("Numeric min/max bounds are only valid for INT or LONG keys: " + key);
        }
        allowedValues = allowedValues == null
                ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(allowedValues));
    }

    public static Builder builder(String key, ConfigValueType type) {
        return new Builder(key, type);
    }

    public static final class Builder {
        private final String key;
        private final ConfigValueType type;
        private boolean required = true;
        private Long min;
        private Long max;
        private final Set<String> allowedValues = new LinkedHashSet<>();
        private String description = "";

        private Builder(String key, ConfigValueType type) {
            this.key = key;
            this.type = type;
        }

        public Builder required() {
            this.required = true;
            return this;
        }

        public Builder optional() {
            this.required = false;
            return this;
        }

        public Builder min(long min) {
            this.min = min;
            return this;
        }

        public Builder max(long max) {
            this.max = max;
            return this;
        }

        public Builder range(long min, long max) {
            this.min = min;
            this.max = max;
            return this;
        }

        public Builder allowedValues(String... values) {
            Objects.requireNonNull(values, "values must not be null");
            this.allowedValues.addAll(Arrays.asList(values));
            return this;
        }

        public Builder description(String description) {
            this.description = description == null ? "" : description;
            return this;
        }

        public ConfigKeyRule build() {
            return new ConfigKeyRule(key, type, required, min, max, allowedValues, description);
        }
    }
}
