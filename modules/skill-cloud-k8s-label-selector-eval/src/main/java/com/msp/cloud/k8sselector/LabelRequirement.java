package com.msp.cloud.k8sselector;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A single parsed Kubernetes label selector requirement.
 */
public final class LabelRequirement {

    private final String key;
    private final SelectorOperator operator;
    private final Set<String> values;

    public LabelRequirement(String key, SelectorOperator operator, Set<String> values) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("label key must not be null or blank");
        }
        Objects.requireNonNull(operator, "operator must not be null");
        this.key = key;
        this.operator = operator;
        Set<String> copy = values == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(values));
        if ((operator == SelectorOperator.EQUALS || operator == SelectorOperator.NOT_EQUALS) && copy.size() != 1) {
            throw new IllegalArgumentException(operator + " requires exactly 1 value");
        }
        if ((operator == SelectorOperator.IN || operator == SelectorOperator.NOT_IN) && copy.isEmpty()) {
            throw new IllegalArgumentException(operator + " requires at least 1 value");
        }
        if ((operator == SelectorOperator.EXISTS || operator == SelectorOperator.DOES_NOT_EXIST) && !copy.isEmpty()) {
            throw new IllegalArgumentException(operator + " must not have values");
        }
        this.values = copy;
    }

    public String key() {
        return key;
    }

    public SelectorOperator operator() {
        return operator;
    }

    public Set<String> values() {
        return values;
    }

    public boolean matches(Map<String, String> labels) {
        Map<String, String> safe = labels == null ? Map.of() : labels;
        boolean hasKey = safe.containsKey(key);
        String actual = safe.get(key);
        return switch (operator) {
            case EQUALS -> hasKey && values.contains(actual);
            case NOT_EQUALS -> !hasKey || !values.contains(actual);
            case IN -> hasKey && values.contains(actual);
            case NOT_IN -> !hasKey || !values.contains(actual);
            case EXISTS -> hasKey;
            case DOES_NOT_EXIST -> !hasKey;
        };
    }

    public String toSelectorString() {
        return switch (operator) {
            case EQUALS -> key + "=" + values.iterator().next();
            case NOT_EQUALS -> key + "!=" + values.iterator().next();
            case IN -> key + " in (" + values.stream().collect(Collectors.joining(",")) + ")";
            case NOT_IN -> key + " notin (" + values.stream().collect(Collectors.joining(",")) + ")";
            case EXISTS -> key;
            case DOES_NOT_EXIST -> "!" + key;
        };
    }

    @Override
    public String toString() {
        return toSelectorString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LabelRequirement other)) return false;
        return key.equals(other.key) && operator == other.operator && values.equals(other.values);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, operator, values);
    }
}
