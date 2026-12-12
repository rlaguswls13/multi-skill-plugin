package com.msp.val.ruleengine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Declarative When-Then forward-chaining business rule engine with descending salience/priority ordering,
 * {@link ExecutionMode#STOP_ON_FIRST_MATCH} and {@link ExecutionMode#MULTI_PASS_CONVERGENCE} modes,
 * and a configurable max-iteration loop guard.
 */
public final class ForwardChainingRuleEngine {

    public static final int DEFAULT_MAX_ITERATIONS = 100;

    private final ExecutionMode mode;
    private final int maxIterations;
    private final boolean failOnMaxIterations;
    private final List<BusinessRule> orderedRules;

    private ForwardChainingRuleEngine(
            ExecutionMode mode,
            int maxIterations,
            boolean failOnMaxIterations,
            List<BusinessRule> rules) {
        if (mode == null) {
            throw new IllegalArgumentException("mode must not be null");
        }
        if (maxIterations <= 0) {
            throw new IllegalArgumentException("maxIterations must be positive");
        }
        if (rules == null) {
            throw new IllegalArgumentException("rules must not be null");
        }
        Set<String> seenIds = new HashSet<>();
        for (BusinessRule rule : rules) {
            if (rule == null) {
                throw new IllegalArgumentException("rule must not be null");
            }
            if (!seenIds.add(rule.id())) {
                throw new IllegalArgumentException("Duplicate rule id: " + rule.id());
            }
        }
        this.mode = mode;
        this.maxIterations = maxIterations;
        this.failOnMaxIterations = failOnMaxIterations;
        // Stable descending sort by salience (definition order breaks ties)
        List<BusinessRule> sorted = new ArrayList<>(rules);
        sorted.sort(Comparator.comparingInt(BusinessRule::salience).reversed());
        this.orderedRules = List.copyOf(sorted);
    }

    public static Builder builder() {
        return new Builder();
    }

    public ExecutionMode mode() {
        return mode;
    }

    public int maxIterations() {
        return maxIterations;
    }

    public List<BusinessRule> rules() {
        return orderedRules;
    }

    public RuleExecutionReport execute(Map<String, Object> initialFacts) {
        FactContext context = new FactContext(initialFacts);
        List<String> firedIds = new ArrayList<>();

        if (mode == ExecutionMode.STOP_ON_FIRST_MATCH) {
            for (BusinessRule rule : orderedRules) {
                if (rule.when().test(context)) {
                    rule.then().accept(context);
                    firedIds.add(rule.id());
                    break;
                }
            }
            return new RuleExecutionReport(
                    mode,
                    firedIds,
                    1,
                    true,
                    false,
                    context.snapshot());
        }

        // MULTI_PASS_CONVERGENCE
        Set<String> firedOnceIds = new HashSet<>();
        int iterations = 0;
        boolean converged = false;

        while (iterations < maxIterations) {
            iterations++;
            boolean anyStateChanged = false;

            for (BusinessRule rule : orderedRules) {
                if (rule.fireOnce() && firedOnceIds.contains(rule.id())) {
                    continue;
                }
                if (rule.when().test(context)) {
                    context.consumeDirty(); // reset before action
                    rule.then().accept(context);
                    firedIds.add(rule.id());
                    if (rule.fireOnce()) {
                        firedOnceIds.add(rule.id());
                    }
                    if (context.consumeDirty()) {
                        anyStateChanged = true;
                    }
                }
            }

            if (!anyStateChanged) {
                converged = true;
                break;
            }
        }

        boolean maxReached = !converged;
        if (maxReached && failOnMaxIterations) {
            throw new IllegalStateException(
                    "Forward-chaining rule engine failed to converge within maxIterations=" + maxIterations);
        }

        return new RuleExecutionReport(
                mode,
                firedIds,
                iterations,
                converged,
                maxReached,
                context.snapshot());
    }

    public static final class Builder {
        private ExecutionMode mode = ExecutionMode.MULTI_PASS_CONVERGENCE;
        private int maxIterations = DEFAULT_MAX_ITERATIONS;
        private boolean failOnMaxIterations = false;
        private final List<BusinessRule> rules = new ArrayList<>();

        public Builder mode(ExecutionMode mode) {
            this.mode = mode;
            return this;
        }

        public Builder maxIterations(int maxIterations) {
            this.maxIterations = maxIterations;
            return this;
        }

        public Builder failOnMaxIterations(boolean failOnMaxIterations) {
            this.failOnMaxIterations = failOnMaxIterations;
            return this;
        }

        public Builder addRule(BusinessRule rule) {
            this.rules.add(rule);
            return this;
        }

        public Builder rule(String id, int salience, Predicate<FactContext> when, Consumer<FactContext> then) {
            return addRule(BusinessRule.of(id, salience, when, then));
        }

        public Builder fireOnceRule(String id, int salience, Predicate<FactContext> when, Consumer<FactContext> then) {
            return addRule(BusinessRule.fireOnce(id, salience, when, then));
        }

        public ForwardChainingRuleEngine build() {
            return new ForwardChainingRuleEngine(mode, maxIterations, failOnMaxIterations, rules);
        }
    }
}
