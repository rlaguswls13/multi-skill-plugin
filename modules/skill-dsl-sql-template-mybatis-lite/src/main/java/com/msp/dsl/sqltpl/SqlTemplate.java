package com.msp.dsl.sqltpl;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compiled immutable dynamic SQL template that binds parameters safely into {@link BoundSql}.
 */
public final class SqlTemplate {

    private static final Pattern PARAM_PATTERN = Pattern.compile("#\\{\\s*([A-Za-z_][A-Za-z0-9_.]*)\\s*}");
    private static final Pattern LEADING_AND_OR = Pattern.compile("^(?i)(?:AND|OR)\\b\\s*");
    private static final Pattern TRAILING_COMMA = Pattern.compile(",\\s*$");

    sealed interface Node permits TextNode, IfNode, WhereNode, SetNode, ForeachNode {
    }

    record TextNode(String sqlText) implements Node {
    }

    record IfNode(String testExpr, List<Node> children) implements Node {
    }

    record WhereNode(List<Node> children) implements Node {
    }

    record SetNode(List<Node> children) implements Node {
    }

    record ForeachNode(
            String collectionPath,
            String itemVar,
            String indexVar,
            String open,
            String separator,
            String close,
            List<Node> children) implements Node {
    }

    private final List<Node> nodes;

    SqlTemplate(List<Node> nodes) {
        this.nodes = List.copyOf(nodes);
    }

    /**
     * Binds the provided parameters into a parameterized SQL statement with {@code ?} placeholders
     * and an ordered list of bind values.
     */
    public BoundSql bind(Map<String, ?> params) {
        Map<String, Object> env = new LinkedHashMap<>();
        if (params != null) {
            env.putAll(params);
        }
        StringBuilder sql = new StringBuilder();
        List<Object> bindParams = new ArrayList<>();
        renderNodes(nodes, env, sql, bindParams);
        return new BoundSql(normalizeWhitespace(sql.toString()), bindParams);
    }

    private void renderNodes(List<Node> nodeList, Map<String, Object> env, StringBuilder sql, List<Object> bindParams) {
        for (Node node : nodeList) {
            if (node instanceof TextNode textNode) {
                appendAndBind(textNode.sqlText(), env, sql, bindParams);
            } else if (node instanceof IfNode ifNode) {
                if (SqlTestExpr.evaluate(ifNode.testExpr(), env)) {
                    renderNodes(ifNode.children(), env, sql, bindParams);
                }
            } else if (node instanceof WhereNode whereNode) {
                StringBuilder inner = new StringBuilder();
                List<Object> innerParams = new ArrayList<>();
                renderNodes(whereNode.children(), env, inner, innerParams);
                String trimmed = inner.toString().trim();
                if (!trimmed.isEmpty()) {
                    trimmed = LEADING_AND_OR.matcher(trimmed).replaceFirst("").trim();
                    if (!trimmed.isEmpty()) {
                        ensureSpaceBefore(sql);
                        sql.append("WHERE ").append(trimmed);
                        bindParams.addAll(innerParams);
                    }
                }
            } else if (node instanceof SetNode setNode) {
                StringBuilder inner = new StringBuilder();
                List<Object> innerParams = new ArrayList<>();
                renderNodes(setNode.children(), env, inner, innerParams);
                String trimmed = inner.toString().trim();
                if (!trimmed.isEmpty()) {
                    trimmed = TRAILING_COMMA.matcher(trimmed).replaceFirst("").trim();
                    if (!trimmed.isEmpty()) {
                        ensureSpaceBefore(sql);
                        sql.append("SET ").append(trimmed);
                        bindParams.addAll(innerParams);
                    }
                }
            } else if (node instanceof ForeachNode foreachNode) {
                Object rawCollection = SqlTestExpr.resolvePath(foreachNode.collectionPath(), env);
                List<Object> items = toList(rawCollection);
                if (items.isEmpty()) {
                    continue;
                }
                if (!foreachNode.open().isEmpty()) {
                    sql.append(foreachNode.open());
                }
                for (int i = 0; i < items.size(); i++) {
                    if (i > 0 && !foreachNode.separator().isEmpty()) {
                        sql.append(foreachNode.separator());
                    }
                    Map<String, Object> iterEnv = new LinkedHashMap<>(env);
                    iterEnv.put(foreachNode.itemVar(), items.get(i));
                    if (foreachNode.indexVar() != null && !foreachNode.indexVar().isEmpty()) {
                        iterEnv.put(foreachNode.indexVar(), i);
                    }
                    renderNodes(foreachNode.children(), iterEnv, sql, bindParams);
                }
                if (!foreachNode.close().isEmpty()) {
                    sql.append(foreachNode.close());
                }
            }
        }
    }

    private static void appendAndBind(String rawSql, Map<String, Object> env, StringBuilder sql, List<Object> bindParams) {
        Matcher m = PARAM_PATTERN.matcher(rawSql);
        int lastEnd = 0;
        while (m.find()) {
            sql.append(rawSql, lastEnd, m.start());
            String path = m.group(1);
            Object val = SqlTestExpr.resolvePath(path, env);
            sql.append('?');
            bindParams.add(val);
            lastEnd = m.end();
        }
        sql.append(rawSql, lastEnd, rawSql.length());
    }

    private static void ensureSpaceBefore(StringBuilder sql) {
        if (!sql.isEmpty() && !Character.isWhitespace(sql.charAt(sql.length() - 1))) {
            sql.append(' ');
        }
    }

    private static List<Object> toList(Object target) {
        if (target == null) return List.of();
        if (target instanceof List<?> list) return new ArrayList<>(list);
        if (target instanceof Iterable<?> it) {
            List<Object> out = new ArrayList<>();
            for (Object item : it) out.add(item);
            return out;
        }
        if (target.getClass().isArray()) {
            int len = Array.getLength(target);
            List<Object> out = new ArrayList<>(len);
            for (int i = 0; i < len; i++) out.add(Array.get(target, i));
            return out;
        }
        return List.of();
    }

    private static String normalizeWhitespace(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        boolean inWhitespace = false;
        boolean inSingleQuote = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\'') {
                inSingleQuote = !inSingleQuote;
                sb.append(c);
                inWhitespace = false;
            } else if (!inSingleQuote && Character.isWhitespace(c)) {
                if (!inWhitespace && !sb.isEmpty()) {
                    sb.append(' ');
                }
                inWhitespace = true;
            } else {
                sb.append(c);
                inWhitespace = false;
            }
        }
        return sb.toString().trim();
    }
}
