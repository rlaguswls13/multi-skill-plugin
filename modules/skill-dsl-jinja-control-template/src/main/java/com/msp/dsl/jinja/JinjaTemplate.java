package com.msp.dsl.jinja;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compiled immutable Jinja-style control template supporting repeated thread-safe rendering.
 */
public final class JinjaTemplate {

    sealed interface Node permits TextNode, OutputNode, SetNode, IfNode, ForNode {
    }

    record TextNode(String text) implements Node {
    }

    record OutputNode(String expression) implements Node {
    }

    record SetNode(String variable, String expression) implements Node {
    }

    record IfBranch(String condition, List<Node> body) {
    }

    record IfNode(List<IfBranch> branches, List<Node> elseBody) implements Node {
    }

    record ForNode(String itemVar, String iterableExpr, List<Node> body, List<Node> elseBody) implements Node {
    }

    private final List<Node> nodes;
    private final Map<String, JinjaFilter> filters;

    JinjaTemplate(List<Node> nodes, Map<String, JinjaFilter> filters) {
        this.nodes = List.copyOf(nodes);
        this.filters = Collections.unmodifiableMap(new LinkedHashMap<>(filters));
    }

    /**
     * Renders this template against the provided context variables.
     */
    public String render(Map<String, ?> context) {
        Map<String, Object> env = new LinkedHashMap<>();
        if (context != null) {
            env.putAll(context);
        }
        StringBuilder out = new StringBuilder();
        renderNodes(nodes, env, out);
        return out.toString();
    }

    private void renderNodes(List<Node> nodeList, Map<String, Object> env, StringBuilder out) {
        for (Node node : nodeList) {
            if (node instanceof TextNode t) {
                out.append(t.text());
            } else if (node instanceof OutputNode o) {
                Object val = JinjaExpr.evaluate(o.expression(), env, filters);
                if (val != null) {
                    out.append(formatValue(val));
                }
            } else if (node instanceof SetNode s) {
                Object val = JinjaExpr.evaluate(s.expression(), env, filters);
                env.put(s.variable(), val);
            } else if (node instanceof IfNode ifNode) {
                boolean matched = false;
                for (IfBranch branch : ifNode.branches()) {
                    Object cond = JinjaExpr.evaluate(branch.condition(), env, filters);
                    if (JinjaExpr.isTruthy(cond)) {
                        renderNodes(branch.body(), env, out);
                        matched = true;
                        break;
                    }
                }
                if (!matched && !ifNode.elseBody().isEmpty()) {
                    renderNodes(ifNode.elseBody(), env, out);
                }
            } else if (node instanceof ForNode forNode) {
                Object iterable = JinjaExpr.evaluate(forNode.iterableExpr(), env, filters);
                List<Object> items = toList(iterable);
                if (items.isEmpty()) {
                    renderNodes(forNode.elseBody(), env, out);
                } else {
                    int size = items.size();
                    for (int i = 0; i < size; i++) {
                        Map<String, Object> loopScope = new LinkedHashMap<>(env);
                        loopScope.put(forNode.itemVar(), items.get(i));
                        Map<String, Object> loopMeta = new LinkedHashMap<>();
                        loopMeta.put("index", i + 1);
                        loopMeta.put("index0", i);
                        loopMeta.put("first", i == 0);
                        loopMeta.put("last", i == size - 1);
                        loopMeta.put("length", size);
                        loopScope.put("loop", Collections.unmodifiableMap(loopMeta));
                        renderNodes(forNode.body(), loopScope, out);
                    }
                }
            }
        }
    }

    private static List<Object> toList(Object target) {
        if (target == null) return List.of();
        if (target instanceof List<?> list) return new ArrayList<>(list);
        if (target instanceof Iterable<?> it) {
            List<Object> out = new ArrayList<>();
            for (Object o : it) out.add(o);
            return out;
        }
        if (target instanceof Map<?, ?> map) {
            return new ArrayList<>(map.keySet());
        }
        if (target.getClass().isArray()) {
            int len = Array.getLength(target);
            List<Object> out = new ArrayList<>(len);
            for (int i = 0; i < len; i++) out.add(Array.get(target, i));
            return out;
        }
        return List.of();
    }

    private static String formatValue(Object val) {
        if (val instanceof Double d && d == Math.rint(d) && !Double.isInfinite(d)) {
            return Long.toString(d.longValue());
        }
        return val.toString();
    }
}
