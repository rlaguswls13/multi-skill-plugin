package com.msp.val.fluent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Type-safe fluent domain object validator supporting multi-error collection, fail-fast execution,
 * conditional {@code when(...)} rule blocks, and nested object / collection validator composition.
 *
 * @param <T> domain object type being validated
 */
public final class FluentValidator<T> {

    @FunctionalInterface
    private interface ValidationStep<T> {
        void apply(T target, String pathPrefix, ValidationMode mode, List<FieldViolation> sink);
    }

    private final ValidationMode mode;
    private final List<ValidationStep<T>> steps;

    private FluentValidator(ValidationMode mode, List<ValidationStep<T>> steps) {
        this.mode = Objects.requireNonNull(mode, "mode must not be null");
        this.steps = List.copyOf(steps);
    }

    public static <T> Builder<T> builder() {
        return new Builder<>(ValidationMode.COLLECT_ALL);
    }

    public static <T> Builder<T> builder(ValidationMode mode) {
        return new Builder<>(mode);
    }

    public ValidationMode mode() {
        return mode;
    }

    public ValidationResult validate(T target) {
        return validate(target, "");
    }

    public ValidationResult validate(T target, String pathPrefix) {
        String prefix = pathPrefix == null ? "" : pathPrefix;
        if (target == null) {
            return new ValidationResult(List.of(
                    new FieldViolation(prefix.isEmpty() ? "$root" : prefix, "NULL_TARGET", "Target object must not be null", null)
            ));
        }
        List<FieldViolation> violations = new ArrayList<>();
        for (ValidationStep<T> step : steps) {
            step.apply(target, prefix, mode, violations);
            if (mode == ValidationMode.FAIL_FAST && !violations.isEmpty()) {
                break;
            }
        }
        return new ValidationResult(violations);
    }

    public void validateOrThrow(T target) {
        validate(target).throwIfInvalid();
    }

    private static String joinPath(String prefix, String fieldPath) {
        if (prefix == null || prefix.isEmpty()) {
            return fieldPath;
        }
        if (fieldPath == null || fieldPath.isEmpty()) {
            return prefix;
        }
        return prefix + "." + fieldPath;
    }

    public static final class Builder<T> {

        private ValidationMode mode;
        private final List<ValidationStep<T>> steps = new ArrayList<>();

        private Builder(ValidationMode mode) {
            this.mode = Objects.requireNonNull(mode, "mode must not be null");
        }

        public Builder<T> mode(ValidationMode mode) {
            this.mode = Objects.requireNonNull(mode, "mode must not be null");
            return this;
        }

        public <F> Builder<T> rule(
                String fieldPath,
                Function<T, F> extractor,
                Predicate<F> predicate,
                String errorCode,
                String message) {
            Objects.requireNonNull(fieldPath, "fieldPath must not be null");
            Objects.requireNonNull(extractor, "extractor must not be null");
            Objects.requireNonNull(predicate, "predicate must not be null");
            Objects.requireNonNull(errorCode, "errorCode must not be null");
            Objects.requireNonNull(message, "message must not be null");

            steps.add((target, prefix, execMode, sink) -> {
                F value = extractor.apply(target);
                if (!predicate.test(value)) {
                    sink.add(new FieldViolation(joinPath(prefix, fieldPath), errorCode, message, value));
                }
            });
            return this;
        }

        public <F> Builder<T> notNull(String fieldPath, Function<T, F> extractor, String message) {
            return rule(fieldPath, extractor, Objects::nonNull, "NOT_NULL", message);
        }

        public Builder<T> notBlank(String fieldPath, Function<T, String> extractor, String message) {
            return rule(fieldPath, extractor, s -> s != null && !s.isBlank(), "NOT_BLANK", message);
        }

        public Builder<T> minLength(String fieldPath, Function<T, String> extractor, int min, String message) {
            if (min < 0) {
                throw new IllegalArgumentException("min length must be >= 0");
            }
            return rule(fieldPath, extractor, s -> s == null || s.length() >= min, "MIN_LENGTH", message);
        }

        public Builder<T> maxLength(String fieldPath, Function<T, String> extractor, int max, String message) {
            if (max < 0) {
                throw new IllegalArgumentException("max length must be >= 0");
            }
            return rule(fieldPath, extractor, s -> s == null || s.length() <= max, "MAX_LENGTH", message);
        }

        public Builder<T> matches(
                String fieldPath,
                Function<T, String> extractor,
                Pattern pattern,
                String errorCode,
                String message) {
            Objects.requireNonNull(pattern, "pattern must not be null");
            return rule(fieldPath, extractor, s -> s == null || pattern.matcher(s).matches(), errorCode, message);
        }

        public Builder<T> range(
                String fieldPath,
                Function<T, ? extends Number> extractor,
                double min,
                double max,
                String message) {
            if (min > max) {
                throw new IllegalArgumentException("min must be <= max");
            }
            return rule(
                    fieldPath,
                    extractor,
                    n -> n == null || (n.doubleValue() >= min && n.doubleValue() <= max),
                    "OUT_OF_RANGE",
                    message
            );
        }

        public Builder<T> when(Predicate<T> condition, Consumer<Builder<T>> conditionalRules) {
            Objects.requireNonNull(condition, "condition must not be null");
            Objects.requireNonNull(conditionalRules, "conditionalRules must not be null");

            Builder<T> nestedBuilder = new Builder<>(this.mode);
            conditionalRules.accept(nestedBuilder);
            List<ValidationStep<T>> conditionalSteps = List.copyOf(nestedBuilder.steps);

            steps.add((target, prefix, execMode, sink) -> {
                if (condition.test(target)) {
                    for (ValidationStep<T> step : conditionalSteps) {
                        step.apply(target, prefix, execMode, sink);
                        if (execMode == ValidationMode.FAIL_FAST && !sink.isEmpty()) {
                            return;
                        }
                    }
                }
            });
            return this;
        }

        public <N> Builder<T> nested(
                String fieldPath,
                Function<T, N> extractor,
                FluentValidator<N> nestedValidator) {
            Objects.requireNonNull(fieldPath, "fieldPath must not be null");
            Objects.requireNonNull(extractor, "extractor must not be null");
            Objects.requireNonNull(nestedValidator, "nestedValidator must not be null");

            steps.add((target, prefix, execMode, sink) -> {
                N nestedValue = extractor.apply(target);
                if (nestedValue == null) {
                    return;
                }
                String nestedPrefix = joinPath(prefix, fieldPath);
                ValidationResult nestedResult = nestedValidator.validate(nestedValue, nestedPrefix);
                for (FieldViolation violation : nestedResult.violations()) {
                    sink.add(violation);
                    if (execMode == ValidationMode.FAIL_FAST) {
                        return;
                    }
                }
            });
            return this;
        }

        public <N> Builder<T> nestedEach(
                String fieldPath,
                Function<T, ? extends Collection<N>> extractor,
                FluentValidator<N> itemValidator) {
            Objects.requireNonNull(fieldPath, "fieldPath must not be null");
            Objects.requireNonNull(extractor, "extractor must not be null");
            Objects.requireNonNull(itemValidator, "itemValidator must not be null");

            steps.add((target, prefix, execMode, sink) -> {
                Collection<N> items = extractor.apply(target);
                if (items == null) {
                    return;
                }
                String basePath = joinPath(prefix, fieldPath);
                int index = 0;
                for (N item : items) {
                    String itemPath = basePath + "[" + index + "]";
                    ValidationResult itemResult = itemValidator.validate(item, itemPath);
                    for (FieldViolation violation : itemResult.violations()) {
                        sink.add(violation);
                        if (execMode == ValidationMode.FAIL_FAST) {
                            return;
                        }
                    }
                    index++;
                }
            });
            return this;
        }

        public FluentValidator<T> build() {
            return new FluentValidator<>(mode, steps);
        }
    }
}
