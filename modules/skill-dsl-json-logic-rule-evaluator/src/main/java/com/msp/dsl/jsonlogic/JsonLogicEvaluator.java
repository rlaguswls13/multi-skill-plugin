package com.msp.dsl.jsonlogic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * Standard JsonLogic business rule evaluator operating on pure Java {@link Map}/{@link List} ASTs.
 *
 * <p>Supported operators:
 * {@code var}, {@code if}, {@code ==}, {@code !=}, {@code <}, {@code <=}, {@code >}, {@code >=},
 * {@code and}, {@code or}, {@code !}, {@code +}, {@code -}, {@code *}, {@code /}, {@code in}, {@code missing}.
 */
public class JsonLogicEvaluator {

    private static final JsonLogicEvaluator DEFAULT = new JsonLogicEvaluator();

    private final Map<String, BiFunction<List<Object>, Object, Object>> customOperators = new ConcurrentHashMap<>();

    /**
     * Registers a custom operator receiving raw (unevaluated) argument list and data context.
     */
    public JsonLogicEvaluator registerOperator(String name, BiFunction<List<Object>, Object, Object> handler) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Operator name must not be blank");
        }
        Objects.requireNonNull(handler, "Operator handler must not be null");
        customOperators.put(name, handler);
        return this;
    }

    /**
     * Evaluates a JsonLogic rule AST against the provided data context.
     */
    public Object apply(Object rule, Object data) {
        if (rule == null) {
            return null;
        }
        if (rule instanceof List<?> list) {
            List<Object> result = new ArrayList<>(list.size());
            for (Object item : list) {
                result.add(apply(item, data));
            }
            return result;
        }
        if (!(rule instanceof Map<?, ?> map) || map.isEmpty()) {
            return rule;
        }
        if (map.size() > 1) {
            throw new JsonLogicException("JsonLogic rule object must contain a single operator key, found: " + map.keySet());
        }

        Map.Entry<?, ?> entry = map.entrySet().iterator().next();
        String op = String.valueOf(entry.getKey());
        Object rawArgs = entry.getValue();
        List<Object> args = toArgList(rawArgs);

        BiFunction<List<Object>, Object, Object> custom = customOperators.get(op);
        if (custom != null) {
            return custom.apply(args, data);
        }

        return switch (op) {
            case "var" -> evalVar(args, data);
            case "if" -> evalIf(args, data);
            case "and" -> evalAnd(args, data);
            case "or" -> evalOr(args, data);
            case "!" -> !isTruthy(args.isEmpty() ? null : apply(args.get(0), data));
            case "==" -> evalEquals(args, data);
            case "!=" -> !evalEquals(args, data);
            case "<" -> evalComparison(args, data, ComparisonOp.LT);
            case "<=" -> evalComparison(args, data, ComparisonOp.LTE);
            case ">" -> evalComparison(args, data, ComparisonOp.GT);
            case ">=" -> evalComparison(args, data, ComparisonOp.GTE);
            case "+" -> evalAdd(args, data);
            case "-" -> evalSubtract(args, data);
            case "*" -> evalMultiply(args, data);
            case "/" -> evalDivide(args, data);
            case "in" -> evalIn(args, data);
            case "missing" -> evalMissing(args, data);
            default -> throw new JsonLogicException("Unsupported JsonLogic operator: " + op);
        };
    }

    /**
     * Evaluates a JsonLogic rule and coerces the result using JsonLogic truthiness semantics.
     */
    public boolean applyAsBoolean(Object rule, Object data) {
        return isTruthy(apply(rule, data));
    }

    public static Object applyDefault(Object rule, Object data) {
        return DEFAULT.apply(rule, data);
    }

    public static boolean applyAsBooleanDefault(Object rule, Object data) {
        return DEFAULT.applyAsBoolean(rule, data);
    }

    /**
     * JsonLogic truthiness: {@code null}, {@code false}, {@code 0}, {@code ""}, empty collections,
     * and empty maps are falsy; all other values are truthy.
     */
    public static boolean isTruthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return d != 0.0 && !Double.isNaN(d);
        }
        if (value instanceof CharSequence cs) {
            return cs.length() > 0;
        }
        if (value instanceof Collection<?> c) {
            return !c.isEmpty();
        }
        if (value instanceof Map<?, ?> m) {
            return !m.isEmpty();
        }
        return true;
    }

    // ==================== Operator Implementations ====================

    private Object evalVar(List<Object> args, Object data) {
        if (args.isEmpty()) {
            return data;
        }
        Object keyObj = apply(args.get(0), data);
        Object defaultVal = args.size() > 1 ? apply(args.get(1), data) : null;

        if (keyObj == null || "".equals(keyObj)) {
            return data == null ? defaultVal : data;
        }

        Object resolved = resolvePath(data, String.valueOf(keyObj));
        return resolved == NOT_FOUND ? defaultVal : resolved;
    }

    private Object evalIf(List<Object> args, Object data) {
        int i = 0;
        while (i < args.size() - 1) {
            if (isTruthy(apply(args.get(i), data))) {
                return apply(args.get(i + 1), data);
            }
            i += 2;
        }
        return i == args.size() - 1 ? apply(args.get(i), data) : null;
    }

    private Object evalAnd(List<Object> args, Object data) {
        Object last = Boolean.TRUE;
        for (Object arg : args) {
            last = apply(arg, data);
            if (!isTruthy(last)) {
                return last;
            }
        }
        return last;
    }

    private Object evalOr(List<Object> args, Object data) {
        Object last = Boolean.FALSE;
        for (Object arg : args) {
            last = apply(arg, data);
            if (isTruthy(last)) {
                return last;
            }
        }
        return last;
    }

    private boolean evalEquals(List<Object> args, Object data) {
        if (args.size() < 2) {
            return false;
        }
        Object a = apply(args.get(0), data);
        Object b = apply(args.get(1), data);
        return looseEquals(a, b);
    }

    private enum ComparisonOp { LT, LTE, GT, GTE }

    private boolean evalComparison(List<Object> args, Object data, ComparisonOp op) {
        if (args.size() < 2) {
            return false;
        }
        // Standard JsonLogic supports chained 3-argument comparisons like {"<": [1, x, 10]}
        List<Object> evaluated = new ArrayList<>(args.size());
        for (Object arg : args) {
            evaluated.add(apply(arg, data));
        }
        for (int i = 0; i < evaluated.size() - 1; i++) {
            int cmp = compareValues(evaluated.get(i), evaluated.get(i + 1));
            boolean ok = switch (op) {
                case LT -> cmp < 0;
                case LTE -> cmp <= 0;
                case GT -> cmp > 0;
                case GTE -> cmp >= 0;
            };
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private double evalAdd(List<Object> args, Object data) {
        double sum = 0.0;
        for (Object arg : args) {
            sum += toNumber(apply(arg, data));
        }
        return sum;
    }

    private double evalSubtract(List<Object> args, Object data) {
        if (args.isEmpty()) {
            return 0.0;
        }
        double first = toNumber(apply(args.get(0), data));
        if (args.size() == 1) {
            return -first;
        }
        return first - toNumber(apply(args.get(1), data));
    }

    private double evalMultiply(List<Object> args, Object data) {
        if (args.isEmpty()) {
            return 1.0;
        }
        double prod = 1.0;
        for (Object arg : args) {
            prod *= toNumber(apply(arg, data));
        }
        return prod;
    }

    private double evalDivide(List<Object> args, Object data) {
        if (args.size() < 2) {
            throw new JsonLogicException("Operator '/' requires 2 arguments");
        }
        double left = toNumber(apply(args.get(0), data));
        double right = toNumber(apply(args.get(1), data));
        if (right == 0.0) {
            throw new JsonLogicException("Division by zero");
        }
        return left / right;
    }

    private boolean evalIn(List<Object> args, Object data) {
        if (args.size() < 2) {
            return false;
        }
        Object needle = apply(args.get(0), data);
        Object haystack = apply(args.get(1), data);
        if (haystack instanceof String s) {
            return needle != null && s.contains(String.valueOf(needle));
        }
        if (haystack instanceof Collection<?> col) {
            for (Object item : col) {
                if (looseEquals(needle, item)) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    private List<String> evalMissing(List<Object> args, Object data) {
        List<Object> keys = new ArrayList<>();
        for (Object arg : args) {
            Object evaluated = apply(arg, data);
            if (evaluated instanceof Collection<?> col) {
                keys.addAll(col);
            } else if (evaluated != null) {
                keys.add(evaluated);
            }
        }
        List<String> missing = new ArrayList<>();
        for (Object k : keys) {
            String key = String.valueOf(k);
            Object resolved = resolvePath(data, key);
            if (resolved == NOT_FOUND || resolved == null || "".equals(resolved)) {
                missing.add(key);
            }
        }
        return missing;
    }

    // ==================== Helpers ====================

    private static final Object NOT_FOUND = new Object();

    private static Object resolvePath(Object data, String path) {
        if (data == null) {
            return NOT_FOUND;
        }
        String[] segments = path.split("\\.");
        Object current = data;
        for (String seg : segments) {
            if (current instanceof Map<?, ?> map) {
                if (!map.containsKey(seg)) {
                    return NOT_FOUND;
                }
                current = map.get(seg);
            } else if (current instanceof List<?> list) {
                try {
                    int idx = Integer.parseInt(seg);
                    if (idx < 0 || idx >= list.size()) {
                        return NOT_FOUND;
                    }
                    current = list.get(idx);
                } catch (NumberFormatException e) {
                    return NOT_FOUND;
                }
            } else {
                return NOT_FOUND;
            }
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> toArgList(Object rawArgs) {
        if (rawArgs == null) {
            return Collections.emptyList();
        }
        if (rawArgs instanceof List<?> list) {
            return (List<Object>) list;
        }
        return List.of(rawArgs);
    }

    private static boolean looseEquals(Object a, Object b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        if (a instanceof Number na && b instanceof String sb) {
            try {
                return Double.compare(na.doubleValue(), Double.parseDouble(sb.trim())) == 0;
            } catch (NumberFormatException ignored) {
                return false;
            }
        }
        if (a instanceof String sa && b instanceof Number nb) {
            try {
                return Double.compare(Double.parseDouble(sa.trim()), nb.doubleValue()) == 0;
            } catch (NumberFormatException ignored) {
                return false;
            }
        }
        return a.equals(b);
    }

    private static int compareValues(Object a, Object b) {
        if (a instanceof Number || b instanceof Number) {
            return Double.compare(toNumber(a), toNumber(b));
        }
        if (a instanceof String sa && b instanceof String sb) {
            return sa.compareTo(sb);
        }
        throw new JsonLogicException("Cannot compare " + a + " and " + b);
    }

    private static double toNumber(Object value) {
        if (value == null) {
            return 0.0;
        }
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        if (value instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        if (value instanceof String s) {
            if (s.isBlank()) {
                return 0.0;
            }
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                throw new JsonLogicException("Cannot convert string to number: '" + s + "'");
            }
        }
        throw new JsonLogicException("Cannot convert value to number: " + value);
    }
}
