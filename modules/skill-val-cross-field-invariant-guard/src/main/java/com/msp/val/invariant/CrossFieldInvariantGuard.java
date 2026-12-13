package com.msp.val.invariant;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Declarative cross-field invariant guard supporting date/number ordering, field equality/inequality,
 * mutual exclusion ({@code xor}), conditional requirements ({@code requiredIf}), and numeric sum/percentage constraints.
 *
 * @param <T> target domain object type
 */
public final class CrossFieldInvariantGuard<T> {

    @FunctionalInterface
    private interface InvariantCheck<T> {
        void evaluate(T target, List<InvariantViolation> sink);
    }

    private final List<InvariantCheck<T>> checks;

    private CrossFieldInvariantGuard(List<InvariantCheck<T>> checks) {
        this.checks = List.copyOf(checks);
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    public InvariantResult evaluate(T target) {
        if (target == null) {
            return new InvariantResult(List.of(
                    new InvariantViolation("targetNotNull", List.of("$root"), "NULL_TARGET", "Target must not be null")
            ));
        }
        List<InvariantViolation> violations = new ArrayList<>();
        for (InvariantCheck<T> check : checks) {
            check.evaluate(target, violations);
        }
        return new InvariantResult(violations);
    }

    public void requireValid(T target) {
        evaluate(target).throwIfViolated();
    }

    private static boolean isPresent(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof String s) {
            return !s.isBlank();
        }
        return true;
    }

    private static BigDecimal toBigDecimal(Number number) {
        if (number == null) {
            return BigDecimal.ZERO;
        }
        if (number instanceof BigDecimal bd) {
            return bd;
        }
        if (number instanceof Integer || number instanceof Long || number instanceof Short || number instanceof Byte) {
            return BigDecimal.valueOf(number.longValue());
        }
        return BigDecimal.valueOf(number.doubleValue());
    }

    public static final class Builder<T> {

        private final List<InvariantCheck<T>> checks = new ArrayList<>();

        private Builder() {
        }

        /**
         * Verifies {@code first < second} (or {@code first <= second} when {@code allowEqual} is true).
         * Skips if either field is null.
         */
        public <C extends Comparable<C>> Builder<T> ordered(
                String ruleName,
                String firstField,
                Function<T, C> firstExtractor,
                String secondField,
                Function<T, C> secondExtractor,
                boolean allowEqual,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(firstField, "firstField must not be null");
            Objects.requireNonNull(firstExtractor, "firstExtractor must not be null");
            Objects.requireNonNull(secondField, "secondField must not be null");
            Objects.requireNonNull(secondExtractor, "secondExtractor must not be null");
            Objects.requireNonNull(message, "message must not be null");

            checks.add((target, sink) -> {
                C first = firstExtractor.apply(target);
                C second = secondExtractor.apply(target);
                if (first == null || second == null) {
                    return;
                }
                int cmp = first.compareTo(second);
                boolean ok = allowEqual ? cmp <= 0 : cmp < 0;
                if (!ok) {
                    sink.add(new InvariantViolation(
                            ruleName, List.of(firstField, secondField), "ORDER_VIOLATION", message));
                }
            });
            return this;
        }

        /**
         * Verifies two fields are equal (e.g. password and confirmPassword).
         */
        public <V> Builder<T> equalFields(
                String ruleName,
                String firstField,
                Function<T, V> firstExtractor,
                String secondField,
                Function<T, V> secondExtractor,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(firstField, "firstField must not be null");
            Objects.requireNonNull(firstExtractor, "firstExtractor must not be null");
            Objects.requireNonNull(secondField, "secondField must not be null");
            Objects.requireNonNull(secondExtractor, "secondExtractor must not be null");
            Objects.requireNonNull(message, "message must not be null");

            checks.add((target, sink) -> {
                V first = firstExtractor.apply(target);
                V second = secondExtractor.apply(target);
                if (!Objects.equals(first, second)) {
                    sink.add(new InvariantViolation(
                            ruleName, List.of(firstField, secondField), "FIELDS_NOT_EQUAL", message));
                }
            });
            return this;
        }

        /**
         * Verifies two fields are not equal (e.g. newPassword != currentPassword).
         */
        public <V> Builder<T> notEqualFields(
                String ruleName,
                String firstField,
                Function<T, V> firstExtractor,
                String secondField,
                Function<T, V> secondExtractor,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(firstField, "firstField must not be null");
            Objects.requireNonNull(firstExtractor, "firstExtractor must not be null");
            Objects.requireNonNull(secondField, "secondField must not be null");
            Objects.requireNonNull(secondExtractor, "secondExtractor must not be null");
            Objects.requireNonNull(message, "message must not be null");

            checks.add((target, sink) -> {
                V first = firstExtractor.apply(target);
                V second = secondExtractor.apply(target);
                if (first != null && Objects.equals(first, second)) {
                    sink.add(new InvariantViolation(
                            ruleName, List.of(firstField, secondField), "FIELDS_MUST_DIFFER", message));
                }
            });
            return this;
        }

        /**
         * Enforces mutual exclusion between two fields.
         * If {@code requireOne} is true, exactly one must be present; otherwise at most one may be present.
         */
        public Builder<T> xor(
                String ruleName,
                String firstField,
                Function<T, ?> firstExtractor,
                String secondField,
                Function<T, ?> secondExtractor,
                boolean requireOne,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(firstField, "firstField must not be null");
            Objects.requireNonNull(firstExtractor, "firstExtractor must not be null");
            Objects.requireNonNull(secondField, "secondField must not be null");
            Objects.requireNonNull(secondExtractor, "secondExtractor must not be null");
            Objects.requireNonNull(message, "message must not be null");

            checks.add((target, sink) -> {
                boolean p1 = isPresent(firstExtractor.apply(target));
                boolean p2 = isPresent(secondExtractor.apply(target));
                boolean valid = requireOne ? (p1 ^ p2) : !(p1 && p2);
                if (!valid) {
                    sink.add(new InvariantViolation(
                            ruleName, List.of(firstField, secondField), "XOR_VIOLATION", message));
                }
            });
            return this;
        }

        /**
         * Requires {@code requiredField} to be present whenever {@code triggerCondition} holds.
         */
        public Builder<T> requiredIf(
                String ruleName,
                String triggerField,
                Predicate<T> triggerCondition,
                String requiredField,
                Function<T, ?> requiredExtractor,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(triggerField, "triggerField must not be null");
            Objects.requireNonNull(triggerCondition, "triggerCondition must not be null");
            Objects.requireNonNull(requiredField, "requiredField must not be null");
            Objects.requireNonNull(requiredExtractor, "requiredExtractor must not be null");
            Objects.requireNonNull(message, "message must not be null");

            checks.add((target, sink) -> {
                if (triggerCondition.test(target) && !isPresent(requiredExtractor.apply(target))) {
                    sink.add(new InvariantViolation(
                            ruleName, List.of(triggerField, requiredField), "CONDITIONAL_REQUIRED", message));
                }
            });
            return this;
        }

        /**
         * Verifies that the sum of extracted numbers equals {@code expectedSum} within {@code tolerance}.
         */
        public Builder<T> sumEquals(
                String ruleName,
                List<String> fields,
                Function<T, List<? extends Number>> valuesExtractor,
                BigDecimal expectedSum,
                BigDecimal tolerance,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(fields, "fields must not be null");
            Objects.requireNonNull(valuesExtractor, "valuesExtractor must not be null");
            Objects.requireNonNull(expectedSum, "expectedSum must not be null");
            Objects.requireNonNull(tolerance, "tolerance must not be null");
            Objects.requireNonNull(message, "message must not be null");
            if (tolerance.signum() < 0) {
                throw new IllegalArgumentException("tolerance must be >= 0");
            }

            checks.add((target, sink) -> {
                List<? extends Number> values = valuesExtractor.apply(target);
                BigDecimal sum = BigDecimal.ZERO;
                if (values != null) {
                    for (Number n : values) {
                        sum = sum.add(toBigDecimal(n));
                    }
                }
                if (sum.subtract(expectedSum).abs().compareTo(tolerance) > 0) {
                    sink.add(new InvariantViolation(ruleName, fields, "SUM_MISMATCH", message));
                }
            });
            return this;
        }

        /**
         * Verifies that the sum of extracted numbers does not exceed {@code maxSum}.
         */
        public Builder<T> sumMax(
                String ruleName,
                List<String> fields,
                Function<T, List<? extends Number>> valuesExtractor,
                BigDecimal maxSum,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(fields, "fields must not be null");
            Objects.requireNonNull(valuesExtractor, "valuesExtractor must not be null");
            Objects.requireNonNull(maxSum, "maxSum must not be null");
            Objects.requireNonNull(message, "message must not be null");

            checks.add((target, sink) -> {
                List<? extends Number> values = valuesExtractor.apply(target);
                BigDecimal sum = BigDecimal.ZERO;
                if (values != null) {
                    for (Number n : values) {
                        sum = sum.add(toBigDecimal(n));
                    }
                }
                if (sum.compareTo(maxSum) > 0) {
                    sink.add(new InvariantViolation(ruleName, fields, "SUM_EXCEEDS_MAX", message));
                }
            });
            return this;
        }

        /**
         * Registers a custom cross-field invariant predicate.
         */
        public Builder<T> invariant(
                String ruleName,
                List<String> fields,
                Predicate<T> predicate,
                String errorCode,
                String message) {
            Objects.requireNonNull(ruleName, "ruleName must not be null");
            Objects.requireNonNull(fields, "fields must not be null");
            Objects.requireNonNull(predicate, "predicate must not be null");
            Objects.requireNonNull(errorCode, "errorCode must not be null");
            Objects.requireNonNull(message, "message must not be null");

            checks.add((target, sink) -> {
                if (!predicate.test(target)) {
                    sink.add(new InvariantViolation(ruleName, fields, errorCode, message));
                }
            });
            return this;
        }

        public CrossFieldInvariantGuard<T> build() {
            return new CrossFieldInvariantGuard<>(checks);
        }
    }
}
