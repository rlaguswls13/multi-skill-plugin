package com.msp.cloud.featureflag;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable evaluation context carrying subject identity and custom attributes
 * used during feature flag evaluation.
 */
public final class EvaluationContext {

    private final String userId;
    private final String tenantId;
    private final Map<String, String> attributes;

    private EvaluationContext(Builder builder) {
        this.userId = builder.userId;
        this.tenantId = builder.tenantId;
        this.attributes = Collections.unmodifiableMap(new LinkedHashMap<>(builder.attributes));
    }

    public static EvaluationContext ofUser(String userId) {
        return builder().userId(userId).build();
    }

    public static EvaluationContext ofUserAndTenant(String userId, String tenantId) {
        return builder().userId(userId).tenantId(tenantId).build();
    }

    public static EvaluationContext of(String userId, String tenantId, Map<String, String> attributes) {
        Builder b = builder().userId(userId).tenantId(tenantId);
        if (attributes != null) {
            b.attributes(attributes);
        }
        return b.build();
    }

    public static EvaluationContext empty() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public String userId() {
        return userId;
    }

    public String tenantId() {
        return tenantId;
    }

    public Map<String, String> attributes() {
        return attributes;
    }

    public String attribute(String key) {
        return attributes.get(key);
    }

    /**
     * Returns the primary bucketing subject: userId if non-blank, otherwise tenantId (may be null).
     */
    public String bucketingKey() {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        if (tenantId != null && !tenantId.isBlank()) {
            return tenantId;
        }
        return null;
    }

    public static final class Builder {
        private String userId;
        private String tenantId;
        private final Map<String, String> attributes = new LinkedHashMap<>();

        public Builder userId(String userId) {
            this.userId = userId;
            return this;
        }

        public Builder tenantId(String tenantId) {
            this.tenantId = tenantId;
            return this;
        }

        public Builder attribute(String key, String value) {
            Objects.requireNonNull(key, "attribute key must not be null");
            if (value != null) {
                this.attributes.put(key, value);
            }
            return this;
        }

        public Builder attributes(Map<String, String> attrs) {
            Objects.requireNonNull(attrs, "attributes map must not be null");
            attrs.forEach(this::attribute);
            return this;
        }

        public EvaluationContext build() {
            return new EvaluationContext(this);
        }
    }
}
