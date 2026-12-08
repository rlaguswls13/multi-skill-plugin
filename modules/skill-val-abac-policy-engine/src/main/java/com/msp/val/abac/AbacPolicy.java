package com.msp.val.abac;

import java.util.function.Predicate;

/**
 * Immutable ABAC policy rule combining an identifier, description, effect, and predicate condition.
 */
public record AbacPolicy(
        String id,
        String description,
        PolicyEffect effect,
        Predicate<AbacRequest> condition
) {
    public AbacPolicy {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Policy id must not be null or blank");
        }
        if (effect == null) {
            throw new IllegalArgumentException("Policy effect must not be null");
        }
        if (condition == null) {
            throw new IllegalArgumentException("Policy condition must not be null");
        }
        id = id.trim();
        description = description == null ? "" : description.trim();
    }

    public static AbacPolicy permit(String id, String description, Predicate<AbacRequest> condition) {
        return new AbacPolicy(id, description, PolicyEffect.PERMIT, condition);
    }

    public static AbacPolicy deny(String id, String description, Predicate<AbacRequest> condition) {
        return new AbacPolicy(id, description, PolicyEffect.DENY, condition);
    }
}
