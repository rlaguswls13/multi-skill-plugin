package com.msp.val.abac;

import java.util.Collection;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Composable predicate helpers for constructing readable ABAC attribute conditions.
 */
public final class AbacPredicates {

    private AbacPredicates() {
    }

    public static Predicate<AbacRequest> subjectEquals(String key, Object expected) {
        return req -> Objects.equals(req.subject(key), expected);
    }

    public static Predicate<AbacRequest> resourceEquals(String key, Object expected) {
        return req -> Objects.equals(req.resource(key), expected);
    }

    public static Predicate<AbacRequest> actionEquals(String key, Object expected) {
        return req -> Objects.equals(req.action(key), expected);
    }

    public static Predicate<AbacRequest> envEquals(String key, Object expected) {
        return req -> Objects.equals(req.environment(key), expected);
    }

    public static Predicate<AbacRequest> subjectIn(String key, Collection<?> allowedValues) {
        return req -> allowedValues != null && allowedValues.contains(req.subject(key));
    }

    public static Predicate<AbacRequest> subjectResourceMatch(String subjectKey, String resourceKey) {
        return req -> {
            Object left = req.subject(subjectKey);
            Object right = req.resource(resourceKey);
            return left != null && Objects.equals(left, right);
        };
    }

    public static Predicate<AbacRequest> subjectNumberAtLeast(String key, double threshold) {
        return req -> req.subject(key) instanceof Number n && n.doubleValue() >= threshold;
    }

    public static Predicate<AbacRequest> envNumberBetween(String key, double minInclusive, double maxInclusive) {
        return req -> req.environment(key) instanceof Number n
                && n.doubleValue() >= minInclusive
                && n.doubleValue() <= maxInclusive;
    }
}
