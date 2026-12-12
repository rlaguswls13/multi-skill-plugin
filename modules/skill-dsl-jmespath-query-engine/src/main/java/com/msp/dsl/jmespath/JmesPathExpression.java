package com.msp.dsl.jmespath;

/**
 * A compiled, immutable JMESPath-lite query expression.
 */
public final class JmesPathExpression {

    private final String query;
    private final JmesPathEngine.Node root;

    JmesPathExpression(String query, JmesPathEngine.Node root) {
        this.query = query;
        this.root = root;
    }

    public String query() {
        return query;
    }

    public Object search(Object data) {
        return JmesPathEngine.evalNode(root, data);
    }
}
