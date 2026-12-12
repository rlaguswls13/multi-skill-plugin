package com.msp.val.decisiontable;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Declarative predicate for a single decision table input column.
 */
@FunctionalInterface
public interface ColumnPredicate {

    boolean matches(Object value);

    static ColumnPredicate any() {
        return value -> true;
    }

    static ColumnPredicate eq(Object expected) {
        return value -> valuesEqual(value, expected);
    }

    static ColumnPredicate ne(Object excluded) {
        return value -> !valuesEqual(value, excluded);
    }

    static ColumnPredicate in(Object... allowed) {
        if (allowed == null || allowed.length == 0) {
            throw new IllegalArgumentException("allowed values must not be null or empty");
        }
        return in(Arrays.asList(allowed));
    }

    static ColumnPredicate in(Collection<?> allowed) {
        if (allowed == null || allowed.isEmpty()) {
            throw new IllegalArgumentException("allowed values must not be null or empty");
        }
        List<Object> snapshot = List.copyOf(allowed);
        return value -> {
            for (Object candidate : snapshot) {
                if (valuesEqual(value, candidate)) {
                    return true;
                }
            }
            return false;
        };
    }

    static ColumnPredicate between(Number minInclusive, Number maxInclusive) {
        if (minInclusive == null || maxInclusive == null) {
            throw new IllegalArgumentException("between bounds must not be null");
        }
        BigDecimal min = toBigDecimal(minInclusive);
        BigDecimal max = toBigDecimal(maxInclusive);
        if (min.compareTo(max) > 0) {
            throw new IllegalArgumentException("minInclusive (" + min + ") must be <= maxInclusive (" + max + ")");
        }
        return value -> {
            BigDecimal actual = tryBigDecimal(value);
            return actual != null && actual.compareTo(min) >= 0 && actual.compareTo(max) <= 0;
        };
    }

    static ColumnPredicate gt(Number threshold) {
        if (threshold == null) {
            throw new IllegalArgumentException("threshold must not be null");
        }
        BigDecimal limit = toBigDecimal(threshold);
        return value -> {
            BigDecimal actual = tryBigDecimal(value);
            return actual != null && actual.compareTo(limit) > 0;
        };
    }

    static ColumnPredicate gte(Number threshold) {
        if (threshold == null) {
            throw new IllegalArgumentException("threshold must not be null");
        }
        BigDecimal limit = toBigDecimal(threshold);
        return value -> {
            BigDecimal actual = tryBigDecimal(value);
            return actual != null && actual.compareTo(limit) >= 0;
        };
    }

    static ColumnPredicate lt(Number threshold) {
        if (threshold == null) {
            throw new IllegalArgumentException("threshold must not be null");
        }
        BigDecimal limit = toBigDecimal(threshold);
        return value -> {
            BigDecimal actual = tryBigDecimal(value);
            return actual != null && actual.compareTo(limit) < 0;
        };
    }

    static ColumnPredicate lte(Number threshold) {
        if (threshold == null) {
            throw new IllegalArgumentException("threshold must not be null");
        }
        BigDecimal limit = toBigDecimal(threshold);
        return value -> {
            BigDecimal actual = tryBigDecimal(value);
            return actual != null && actual.compareTo(limit) <= 0;
        };
    }

    private static boolean valuesEqual(Object actual, Object expected) {
        if (actual == expected) {
            return true;
        }
        if (actual == null || expected == null) {
            return false;
        }
        if (actual instanceof Number n1 && expected instanceof Number n2) {
            return toBigDecimal(n1).compareTo(toBigDecimal(n2)) == 0;
        }
        return Objects.equals(actual, expected);
    }

    private static BigDecimal tryBigDecimal(Object value) {
        if (value instanceof Number n) {
            return toBigDecimal(n);
        }
        return null;
    }

    private static BigDecimal toBigDecimal(Number n) {
        if (n instanceof BigDecimal bd) {
            return bd;
        }
        if (n instanceof Integer || n instanceof Long || n instanceof Short || n instanceof Byte) {
            return BigDecimal.valueOf(n.longValue());
        }
        double d = n.doubleValue();
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            throw new IllegalArgumentException("Non-finite number not supported: " + d);
        }
        return BigDecimal.valueOf(d);
    }
}
