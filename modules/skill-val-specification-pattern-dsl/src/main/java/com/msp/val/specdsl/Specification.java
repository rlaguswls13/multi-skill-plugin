package com.msp.val.specdsl;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Composable domain Specification Pattern DSL ({@code and}, {@code or}, {@code not},
 * {@code allOf}, {@code anyOf}) with structured explanation trees via {@link #explain(Object)}.
 */
public interface Specification<T> {

    String name();

    boolean isSatisfiedBy(T candidate);

    EvaluationNode explain(T candidate);

    default Specification<T> and(Specification<T> other) {
        if (other == null) {
            throw new IllegalArgumentException("other specification must not be null");
        }
        return and("(" + this.name() + " AND " + other.name() + ")", other);
    }

    default Specification<T> and(String compositeName, Specification<T> other) {
        if (other == null) {
            throw new IllegalArgumentException("other specification must not be null");
        }
        return allOf(compositeName, List.of(this, other));
    }

    default Specification<T> or(Specification<T> other) {
        if (other == null) {
            throw new IllegalArgumentException("other specification must not be null");
        }
        return or("(" + this.name() + " OR " + other.name() + ")", other);
    }

    default Specification<T> or(String compositeName, Specification<T> other) {
        if (other == null) {
            throw new IllegalArgumentException("other specification must not be null");
        }
        return anyOf(compositeName, List.of(this, other));
    }

    default Specification<T> not() {
        return not("NOT(" + this.name() + ")");
    }

    default Specification<T> not(String compositeName) {
        String label = requireNonBlank(compositeName, "compositeName");
        Specification<T> delegate = this;
        return new Specification<>() {
            @Override
            public String name() {
                return label;
            }

            @Override
            public boolean isSatisfiedBy(T candidate) {
                return !delegate.isSatisfiedBy(candidate);
            }

            @Override
            public EvaluationNode explain(T candidate) {
                EvaluationNode child = delegate.explain(candidate);
                boolean satisfied = !child.satisfied();
                String reason = satisfied
                        ? "Negated condition '" + delegate.name() + "' was not satisfied"
                        : "Negated condition '" + delegate.name() + "' was unexpectedly satisfied";
                return new EvaluationNode(label, "NOT", satisfied, reason, List.of(child));
            }
        };
    }

    static <T> Specification<T> of(String name, Predicate<T> predicate) {
        String label = requireNonBlank(name, "name");
        return of(
                label,
                predicate,
                c -> label + " satisfied",
                c -> label + " not satisfied");
    }

    static <T> Specification<T> of(
            String name,
            Predicate<T> predicate,
            Function<T, String> passReason,
            Function<T, String> failReason) {
        String label = requireNonBlank(name, "name");
        if (predicate == null) {
            throw new IllegalArgumentException("predicate must not be null");
        }
        if (passReason == null || failReason == null) {
            throw new IllegalArgumentException("reason functions must not be null");
        }
        return new Specification<>() {
            @Override
            public String name() {
                return label;
            }

            @Override
            public boolean isSatisfiedBy(T candidate) {
                return predicate.test(candidate);
            }

            @Override
            public EvaluationNode explain(T candidate) {
                boolean satisfied = predicate.test(candidate);
                String reason = satisfied ? passReason.apply(candidate) : failReason.apply(candidate);
                return new EvaluationNode(label, "LEAF", satisfied, reason, List.of());
            }
        };
    }

    static <T> Specification<T> allOf(String name, List<Specification<T>> specifications) {
        String label = requireNonBlank(name, "name");
        if (specifications == null || specifications.isEmpty()) {
            throw new IllegalArgumentException("specifications must not be null or empty");
        }
        List<Specification<T>> specs = List.copyOf(specifications);
        for (Specification<T> spec : specs) {
            if (spec == null) {
                throw new IllegalArgumentException("specification element must not be null");
            }
        }
        return new Specification<>() {
            @Override
            public String name() {
                return label;
            }

            @Override
            public boolean isSatisfiedBy(T candidate) {
                for (Specification<T> spec : specs) {
                    if (!spec.isSatisfiedBy(candidate)) {
                        return false;
                    }
                }
                return true;
            }

            @Override
            public EvaluationNode explain(T candidate) {
                List<EvaluationNode> children = new ArrayList<>(specs.size());
                boolean allSatisfied = true;
                int failedCount = 0;
                for (Specification<T> spec : specs) {
                    EvaluationNode node = spec.explain(candidate);
                    children.add(node);
                    if (!node.satisfied()) {
                        allSatisfied = false;
                        failedCount++;
                    }
                }
                String reason = allSatisfied
                        ? "All " + specs.size() + " criteria satisfied"
                        : failedCount + " of " + specs.size() + " criteria failed";
                return new EvaluationNode(label, "AND", allSatisfied, reason, children);
            }
        };
    }

    static <T> Specification<T> anyOf(String name, List<Specification<T>> specifications) {
        String label = requireNonBlank(name, "name");
        if (specifications == null || specifications.isEmpty()) {
            throw new IllegalArgumentException("specifications must not be null or empty");
        }
        List<Specification<T>> specs = List.copyOf(specifications);
        for (Specification<T> spec : specs) {
            if (spec == null) {
                throw new IllegalArgumentException("specification element must not be null");
            }
        }
        return new Specification<>() {
            @Override
            public String name() {
                return label;
            }

            @Override
            public boolean isSatisfiedBy(T candidate) {
                for (Specification<T> spec : specs) {
                    if (spec.isSatisfiedBy(candidate)) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public EvaluationNode explain(T candidate) {
                List<EvaluationNode> children = new ArrayList<>(specs.size());
                boolean anySatisfied = false;
                for (Specification<T> spec : specs) {
                    EvaluationNode node = spec.explain(candidate);
                    children.add(node);
                    if (node.satisfied()) {
                        anySatisfied = true;
                    }
                }
                String reason = anySatisfied
                        ? "At least one criterion satisfied"
                        : "None of the " + specs.size() + " criteria were satisfied";
                return new EvaluationNode(label, "OR", anySatisfied, reason, children);
            }
        };
    }

    static <T> Specification<T> named(String name, Specification<T> specification) {
        String label = requireNonBlank(name, "name");
        if (specification == null) {
            throw new IllegalArgumentException("specification must not be null");
        }
        return new Specification<>() {
            @Override
            public String name() {
                return label;
            }

            @Override
            public boolean isSatisfiedBy(T candidate) {
                return specification.isSatisfiedBy(candidate);
            }

            @Override
            public EvaluationNode explain(T candidate) {
                EvaluationNode inner = specification.explain(candidate);
                return new EvaluationNode(label, inner.operator(), inner.satisfied(), inner.reason(), inner.children());
            }
        };
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be null or blank");
        }
        return value.trim();
    }
}
