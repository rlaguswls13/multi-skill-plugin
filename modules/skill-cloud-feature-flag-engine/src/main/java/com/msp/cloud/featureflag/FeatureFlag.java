package com.msp.cloud.featureflag;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable definition of a feature flag with kill-switch, user/tenant allow & deny lists,
 * attribute targeting rules, and deterministic percentage rollout.
 */
public final class FeatureFlag {

    private final String key;
    private final boolean enabled;
    private final boolean defaultValue;
    private final double rolloutPercentage;
    private final String salt;
    private final Set<String> allowUsers;
    private final Set<String> denyUsers;
    private final Set<String> allowTenants;
    private final Set<String> denyTenants;
    private final List<TargetingRule> rules;

    private FeatureFlag(Builder builder) {
        this.key = builder.key;
        this.enabled = builder.enabled;
        this.defaultValue = builder.defaultValue;
        this.rolloutPercentage = builder.rolloutPercentage;
        this.salt = (builder.salt == null || builder.salt.isBlank()) ? builder.key : builder.salt;
        this.allowUsers = Collections.unmodifiableSet(new LinkedHashSet<>(builder.allowUsers));
        this.denyUsers = Collections.unmodifiableSet(new LinkedHashSet<>(builder.denyUsers));
        this.allowTenants = Collections.unmodifiableSet(new LinkedHashSet<>(builder.allowTenants));
        this.denyTenants = Collections.unmodifiableSet(new LinkedHashSet<>(builder.denyTenants));
        this.rules = List.copyOf(builder.rules);
    }

    public static Builder builder(String key) {
        return new Builder(key);
    }

    public String key() {
        return key;
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean defaultValue() {
        return defaultValue;
    }

    public double rolloutPercentage() {
        return rolloutPercentage;
    }

    public String salt() {
        return salt;
    }

    public Set<String> allowUsers() {
        return allowUsers;
    }

    public Set<String> denyUsers() {
        return denyUsers;
    }

    public Set<String> allowTenants() {
        return allowTenants;
    }

    public Set<String> denyTenants() {
        return denyTenants;
    }

    public List<TargetingRule> rules() {
        return rules;
    }

    public static final class Builder {
        private final String key;
        private boolean enabled = true;
        private boolean defaultValue = false;
        private double rolloutPercentage = 0.0;
        private String salt;
        private final Set<String> allowUsers = new LinkedHashSet<>();
        private final Set<String> denyUsers = new LinkedHashSet<>();
        private final Set<String> allowTenants = new LinkedHashSet<>();
        private final Set<String> denyTenants = new LinkedHashSet<>();
        private final List<TargetingRule> rules = new ArrayList<>();

        private Builder(String key) {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("flag key must not be null or blank");
            }
            this.key = key.trim();
        }

        public Builder enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public Builder defaultValue(boolean defaultValue) {
            this.defaultValue = defaultValue;
            return this;
        }

        public Builder rolloutPercentage(double rolloutPercentage) {
            if (Double.isNaN(rolloutPercentage) || rolloutPercentage < 0.0 || rolloutPercentage > 100.0) {
                throw new IllegalArgumentException("rolloutPercentage must be in [0.0, 100.0], got: " + rolloutPercentage);
            }
            this.rolloutPercentage = rolloutPercentage;
            return this;
        }

        public Builder salt(String salt) {
            this.salt = salt;
            return this;
        }

        public Builder allowUser(String userId) {
            if (userId != null && !userId.isBlank()) {
                this.allowUsers.add(userId);
            }
            return this;
        }

        public Builder allowUsers(Collection<String> userIds) {
            Objects.requireNonNull(userIds, "userIds must not be null");
            userIds.forEach(this::allowUser);
            return this;
        }

        public Builder denyUser(String userId) {
            if (userId != null && !userId.isBlank()) {
                this.denyUsers.add(userId);
            }
            return this;
        }

        public Builder denyUsers(Collection<String> userIds) {
            Objects.requireNonNull(userIds, "userIds must not be null");
            userIds.forEach(this::denyUser);
            return this;
        }

        public Builder allowTenant(String tenantId) {
            if (tenantId != null && !tenantId.isBlank()) {
                this.allowTenants.add(tenantId);
            }
            return this;
        }

        public Builder allowTenants(Collection<String> tenantIds) {
            Objects.requireNonNull(tenantIds, "tenantIds must not be null");
            tenantIds.forEach(this::allowTenant);
            return this;
        }

        public Builder denyTenant(String tenantId) {
            if (tenantId != null && !tenantId.isBlank()) {
                this.denyTenants.add(tenantId);
            }
            return this;
        }

        public Builder denyTenants(Collection<String> tenantIds) {
            Objects.requireNonNull(tenantIds, "tenantIds must not be null");
            tenantIds.forEach(this::denyTenant);
            return this;
        }

        public Builder addRule(TargetingRule rule) {
            Objects.requireNonNull(rule, "rule must not be null");
            this.rules.add(rule);
            return this;
        }

        public FeatureFlag build() {
            return new FeatureFlag(this);
        }
    }
}
