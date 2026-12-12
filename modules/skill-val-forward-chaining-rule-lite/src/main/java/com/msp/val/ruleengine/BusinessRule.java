package com.msp.val.ruleengine;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Declarative When-Then business rule with salience (higher fires first) and optional fire-once semantics.
 */
public record BusinessRule(
        String id,
        String description,
        int salience,
        boolean fireOnce,
        Predicate<FactContext> when,
        Consumer<FactContext> then
) {
    public BusinessRule {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("rule id must not be null or blank");
        }
        if (when == null) {
            throw new IllegalArgumentException("when predicate must not be null");
        }
        if (then == null) {
            throw new IllegalArgumentException("then action must not be null");
        }
        id = id.trim();
        description = description == null ? "" : description.trim();
    }

    public static BusinessRule of(
            String id,
            int salience,
            Predicate<FactContext> when,
            Consumer<FactContext> then) {
        return new BusinessRule(id, "", salience, false, when, then);
    }

    public static BusinessRule fireOnce(
            String id,
            int salience,
            Predicate<FactContext> when,
            Consumer<FactContext> then) {
        return new BusinessRule(id, "", salience, true, when, then);
    }
}
