package com.msp.http.graphqlguard;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Security policy thresholds for lightweight GraphQL DoS protection.
 */
public record GraphQlGuardPolicy(
        int maxDepth,
        int maxFields,
        int maxAliases,
        int maxComplexity,
        int maxQueryLength,
        Map<String, Integer> fieldWeights,
        int aliasCost
) {
    public GraphQlGuardPolicy {
        if (maxDepth <= 0) throw new IllegalArgumentException("maxDepth must be > 0");
        if (maxFields <= 0) throw new IllegalArgumentException("maxFields must be > 0");
        if (maxAliases < 0) throw new IllegalArgumentException("maxAliases must be >= 0");
        if (maxComplexity <= 0) throw new IllegalArgumentException("maxComplexity must be > 0");
        if (maxQueryLength <= 0) throw new IllegalArgumentException("maxQueryLength must be > 0");
        if (aliasCost < 0) throw new IllegalArgumentException("aliasCost must be >= 0");
        Map<String, Integer> copy = new LinkedHashMap<>();
        if (fieldWeights != null) {
            for (Map.Entry<String, Integer> e : fieldWeights.entrySet()) {
                Objects.requireNonNull(e.getKey(), "fieldWeight key");
                Objects.requireNonNull(e.getValue(), "fieldWeight value");
                if (e.getValue() < 0) {
                    throw new IllegalArgumentException("fieldWeight must be >= 0 for field: " + e.getKey());
                }
                copy.put(e.getKey(), e.getValue());
            }
        }
        fieldWeights = Collections.unmodifiableMap(copy);
    }

    /** Returns sensible production defaults (depth=10, fields=100, aliases=15, complexity=200, maxLength=16384). */
    public static GraphQlGuardPolicy defaults() {
        return new GraphQlGuardPolicy(10, 100, 15, 200, 16_384, Map.of(), 1);
    }

    public static Builder builder() {
        return new Builder();
    }

    public int weightForField(String fieldName) {
        return fieldWeights.getOrDefault(fieldName, 1);
    }

    public static final class Builder {
        private int maxDepth = 10;
        private int maxFields = 100;
        private int maxAliases = 15;
        private int maxComplexity = 200;
        private int maxQueryLength = 16_384;
        private final Map<String, Integer> fieldWeights = new LinkedHashMap<>();
        private int aliasCost = 1;

        private Builder() {
        }

        public Builder maxDepth(int maxDepth) {
            this.maxDepth = maxDepth;
            return this;
        }

        public Builder maxFields(int maxFields) {
            this.maxFields = maxFields;
            return this;
        }

        public Builder maxAliases(int maxAliases) {
            this.maxAliases = maxAliases;
            return this;
        }

        public Builder maxComplexity(int maxComplexity) {
            this.maxComplexity = maxComplexity;
            return this;
        }

        public Builder maxQueryLength(int maxQueryLength) {
            this.maxQueryLength = maxQueryLength;
            return this;
        }

        public Builder fieldWeight(String fieldName, int cost) {
            this.fieldWeights.put(Objects.requireNonNull(fieldName, "fieldName"), cost);
            return this;
        }

        public Builder aliasCost(int aliasCost) {
            this.aliasCost = aliasCost;
            return this;
        }

        public GraphQlGuardPolicy build() {
            return new GraphQlGuardPolicy(
                    maxDepth, maxFields, maxAliases, maxComplexity, maxQueryLength, fieldWeights, aliasCost
            );
        }
    }
}
