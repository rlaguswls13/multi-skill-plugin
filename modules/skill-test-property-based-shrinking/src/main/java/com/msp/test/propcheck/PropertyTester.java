package com.msp.test.propcheck;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Deterministic property-based testing runner with automatic failure-case shrinking.
 */
public final class PropertyTester {

    private final long seed;
    private final int trials;
    private final int maxShrinkSteps;

    private PropertyTester(long seed, int trials, int maxShrinkSteps) {
        if (trials <= 0) {
            throw new IllegalArgumentException("trials must be positive: " + trials);
        }
        if (maxShrinkSteps < 0) {
            throw new IllegalArgumentException("maxShrinkSteps must not be negative: " + maxShrinkSteps);
        }
        this.seed = seed;
        this.trials = trials;
        this.maxShrinkSteps = maxShrinkSteps;
    }

    public static PropertyTester withSeed(long seed) {
        return new PropertyTester(seed, 100, 1000);
    }

    public static PropertyTester withSeed(long seed, int trials) {
        return new PropertyTester(seed, trials, 1000);
    }

    public static Builder builder() {
        return new Builder();
    }

    // Convenience generator shortcuts
    public static Generator<Integer> ints(int min, int max) {
        return Generators.ints(min, max);
    }

    public static Generator<String> strings(int minLength, int maxLength) {
        return Generators.strings(minLength, maxLength);
    }

    public static Generator<String> strings(int minLength, int maxLength, String alphabet) {
        return Generators.strings(minLength, maxLength, alphabet);
    }

    public static <T> Generator<List<T>> lists(Generator<T> elementGenerator, int minSize, int maxSize) {
        return Generators.lists(elementGenerator, minSize, maxSize);
    }

    /**
     * Checks a boolean predicate property across {@code trials} generated inputs,
     * shrinking the first failing input to a minimal counterexample.
     */
    public <T> PropertyResult<T> check(Generator<T> generator, Predicate<T> property) {
        Objects.requireNonNull(generator, "generator must not be null");
        Objects.requireNonNull(property, "property must not be null");
        Random random = new Random(seed);

        for (int trial = 1; trial <= trials; trial++) {
            T candidate = generator.generate(random);
            EvalOutcome outcome = evaluate(property, candidate);
            if (!outcome.passed) {
                return shrinkFailure(generator, property, trial, candidate, outcome.cause);
            }
        }
        return new PropertyResult<>(true, seed, trials, 0, null, null, null);
    }

    /**
     * Checks an assertion consumer (passing when no exception/AssertionError is thrown).
     */
    public <T> PropertyResult<T> checkAssertion(Generator<T> generator, Consumer<T> assertion) {
        Objects.requireNonNull(assertion, "assertion must not be null");
        return check(generator, value -> {
            assertion.accept(value);
            return true;
        });
    }

    /**
     * Checks the property and throws {@link AssertionError} with the minimal counterexample report on failure.
     */
    public <T> PropertyResult<T> assertHolds(Generator<T> generator, Predicate<T> property) {
        PropertyResult<T> result = check(generator, property);
        if (!result.passed()) {
            AssertionError error = new AssertionError(result.summary());
            if (result.failureCause() != null) {
                error.initCause(result.failureCause());
            }
            throw error;
        }
        return result;
    }

    private <T> PropertyResult<T> shrinkFailure(
            Generator<T> generator,
            Predicate<T> property,
            int failedTrial,
            T original,
            Throwable originalCause
    ) {
        T current = original;
        Throwable currentCause = originalCause;
        int steps = 0;

        while (steps < maxShrinkSteps) {
            List<T> candidates = generator.shrink(current);
            boolean improved = false;
            for (T smaller : candidates) {
                EvalOutcome outcome = evaluate(property, smaller);
                if (!outcome.passed) {
                    current = smaller;
                    currentCause = outcome.cause;
                    steps++;
                    improved = true;
                    break;
                }
            }
            if (!improved) {
                break;
            }
        }
        return new PropertyResult<>(false, seed, failedTrial, steps, original, current, currentCause);
    }

    private <T> EvalOutcome evaluate(Predicate<T> property, T value) {
        try {
            return property.test(value) ? EvalOutcome.PASS : new EvalOutcome(false, null);
        } catch (Throwable t) {
            return new EvalOutcome(false, t);
        }
    }

    private record EvalOutcome(boolean passed, Throwable cause) {
        static final EvalOutcome PASS = new EvalOutcome(true, null);
    }

    public static final class Builder {
        private long seed = 42L;
        private int trials = 100;
        private int maxShrinkSteps = 1000;

        public Builder seed(long seed) {
            this.seed = seed;
            return this;
        }

        public Builder trials(int trials) {
            this.trials = trials;
            return this;
        }

        public Builder maxShrinkSteps(int maxShrinkSteps) {
            this.maxShrinkSteps = maxShrinkSteps;
            return this;
        }

        public PropertyTester build() {
            return new PropertyTester(seed, trials, maxShrinkSteps);
        }
    }
}
