package com.msp.dsl.cel;

import java.util.Map;

/**
 * A compiled, thread-safe, immutable CEL-lite expression ready for repeated evaluation.
 */
public final class CelExpression {

    private final String source;
    private final CelEvaluator.Node root;

    CelExpression(String source, CelEvaluator.Node root) {
        this.source = source;
        this.root = root;
    }

    public String source() {
        return source;
    }

    public Object evaluate(Map<String, ?> context) {
        return CelEvaluator.evalNode(root, context == null ? Map.of() : context);
    }

    public boolean evaluateAsBoolean(Map<String, ?> context) {
        Object result = evaluate(context);
        if (result instanceof Boolean b) {
            return b;
        }
        throw new CelException("Expected boolean result from expression '" + source + "', got: " +
                (result == null ? "null" : result.getClass().getSimpleName()));
    }
}
