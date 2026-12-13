package com.msp.obs.piimasker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Immutable configuration for {@link LogPiiAutoMasker}.
 */
public final class PiiMaskerConfig {

    private static final PiiMaskerConfig DEFAULTS = builder().build();

    private final Set<PiiType> enabledTypes;
    private final List<CustomMaskRule> customRules;

    private PiiMaskerConfig(Set<PiiType> enabledTypes, List<CustomMaskRule> customRules) {
        this.enabledTypes = Collections.unmodifiableSet(enabledTypes);
        this.customRules = List.copyOf(customRules);
    }

    public static PiiMaskerConfig defaults() {
        return DEFAULTS;
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean isEnabled(PiiType type) {
        return enabledTypes.contains(type);
    }

    public Set<PiiType> enabledTypes() {
        return enabledTypes;
    }

    public List<CustomMaskRule> customRules() {
        return customRules;
    }

    public static final class Builder {
        private final EnumSet<PiiType> enabledTypes = EnumSet.allOf(PiiType.class);
        private final List<CustomMaskRule> customRules = new ArrayList<>();

        private Builder() {
        }

        public Builder enableOnly(PiiType... types) {
            Objects.requireNonNull(types, "types must not be null");
            enabledTypes.clear();
            Collections.addAll(enabledTypes, types);
            return this;
        }

        public Builder enable(PiiType type) {
            enabledTypes.add(Objects.requireNonNull(type, "type must not be null"));
            return this;
        }

        public Builder disable(PiiType type) {
            enabledTypes.remove(Objects.requireNonNull(type, "type must not be null"));
            return this;
        }

        public Builder addCustomRule(CustomMaskRule rule) {
            customRules.add(Objects.requireNonNull(rule, "rule must not be null"));
            return this;
        }

        public Builder addCustomRule(String name, String regex, String replacement) {
            return addCustomRule(CustomMaskRule.staticReplacement(name, regex, replacement));
        }

        public Builder addCustomRule(String name, Pattern pattern, Function<String, String> replacer) {
            return addCustomRule(new CustomMaskRule(name, pattern, replacer));
        }

        public PiiMaskerConfig build() {
            return new PiiMaskerConfig(EnumSet.copyOf(enabledTypes), customRules);
        }
    }
}
