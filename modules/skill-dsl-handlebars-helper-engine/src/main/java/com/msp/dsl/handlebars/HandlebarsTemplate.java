package com.msp.dsl.handlebars;

import java.lang.reflect.Array;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compiled immutable Handlebars template ready for repeated thread-safe rendering.
 */
public final class HandlebarsTemplate {

    sealed interface Node permits TextNode, ExprNode, BlockNode {
    }

    record TextNode(String text) implements Node {
    }

    record ExprNode(String name, List<ArgToken> args, Map<String, ArgToken> hash, boolean raw) implements Node {
    }

    record BlockNode(
            String name,
            List<ArgToken> args,
            Map<String, ArgToken> hash,
            List<Node> body,
            List<Node> inverse) implements Node {
    }

    sealed interface ArgToken permits LiteralArg, PathArg {
    }

    record LiteralArg(Object value) implements ArgToken {
    }

    record PathArg(String path) implements ArgToken {
    }

    private record ScopeFrame(Object context, Map<String, Object> dataVars) {
    }

    private final List<Node> nodes;
    private final Map<String, HandlebarsHelper> helpers;

    HandlebarsTemplate(List<Node> nodes, Map<String, HandlebarsHelper> helpers) {
        this.nodes = List.copyOf(nodes);
        this.helpers = Collections.unmodifiableMap(new LinkedHashMap<>(helpers));
    }

    /**
     * Renders this template against a context map.
     */
    public String render(Map<String, ?> context) {
        return render((Object) (context == null ? Map.of() : context));
    }

    /**
     * Renders this template against any context object (typically a {@link Map}).
     */
    public String render(Object context) {
        Deque<ScopeFrame> stack = new ArrayDeque<>();
        stack.push(new ScopeFrame(context == null ? Map.of() : context, Map.of()));
        StringBuilder out = new StringBuilder();
        renderNodes(nodes, stack, out);
        return out.toString();
    }

    private void renderNodes(List<Node> nodeList, Deque<ScopeFrame> stack, StringBuilder out) {
        for (Node node : nodeList) {
            if (node instanceof TextNode textNode) {
                out.append(textNode.text());
            } else if (node instanceof ExprNode exprNode) {
                renderExpr(exprNode, stack, out);
            } else if (node instanceof BlockNode blockNode) {
                renderBlock(blockNode, stack, out);
            }
        }
    }

    private void renderExpr(ExprNode expr, Deque<ScopeFrame> stack, StringBuilder out) {
        HandlebarsHelper helper = helpers.get(expr.name());
        Object value;
        if (helper != null) {
            List<Object> evalArgs = evalArgs(expr.args(), stack);
            Map<String, Object> evalHash = evalHash(expr.hash(), stack);
            HelperOptions opts = new HelperOptions(stack.peek().context(), evalHash, null, null);
            value = helper.apply(evalArgs, opts);
        } else if (!expr.args().isEmpty() || !expr.hash().isEmpty()) {
            throw new HandlebarsException("Unknown Handlebars helper: " + expr.name());
        } else {
            value = resolvePath(expr.name(), stack);
        }

        if (value == null) {
            return;
        }
        if (expr.raw() || value instanceof SafeString) {
            out.append(value.toString());
        } else {
            out.append(escapeHtml(value.toString()));
        }
    }

    private void renderBlock(BlockNode block, Deque<ScopeFrame> stack, StringBuilder out) {
        String name = block.name();
        switch (name) {
            case "if" -> renderIf(block, stack, out, false);
            case "unless" -> renderIf(block, stack, out, true);
            case "each" -> renderEach(block, stack, out);
            case "with" -> renderWith(block, stack, out);
            default -> {
                HandlebarsHelper helper = helpers.get(name);
                if (helper == null) {
                    throw new HandlebarsException("Unknown Handlebars block helper: #" + name);
                }
                List<Object> evalArgs = evalArgs(block.args(), stack);
                Map<String, Object> evalHash = evalHash(block.hash(), stack);
                Object currentCtx = stack.peek().context();
                HelperOptions opts = new HelperOptions(
                        currentCtx,
                        evalHash,
                        customCtx -> renderSubBlock(block.body(), stack, customCtx, Map.of()),
                        customCtx -> renderSubBlock(block.inverse(), stack, customCtx, Map.of())
                );
                Object result = helper.apply(evalArgs, opts);
                if (result != null) {
                    out.append(result.toString());
                }
            }
        }
    }

    private void renderIf(BlockNode block, Deque<ScopeFrame> stack, StringBuilder out, boolean invert) {
        Object cond = block.args().isEmpty() ? null : evalArg(block.args().get(0), stack);
        boolean truthy = isTruthy(cond);
        if (invert) {
            truthy = !truthy;
        }
        if (truthy) {
            renderNodes(block.body(), stack, out);
        } else if (!block.inverse().isEmpty()) {
            renderNodes(block.inverse(), stack, out);
        }
    }

    private void renderWith(BlockNode block, Deque<ScopeFrame> stack, StringBuilder out) {
        Object target = block.args().isEmpty() ? null : evalArg(block.args().get(0), stack);
        if (isTruthy(target)) {
            stack.push(new ScopeFrame(target, Map.of()));
            try {
                renderNodes(block.body(), stack, out);
            } finally {
                stack.pop();
            }
        } else if (!block.inverse().isEmpty()) {
            renderNodes(block.inverse(), stack, out);
        }
    }

    private void renderEach(BlockNode block, Deque<ScopeFrame> stack, StringBuilder out) {
        Object target = block.args().isEmpty() ? null : evalArg(block.args().get(0), stack);
        if (target instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                renderNodes(block.inverse(), stack, out);
                return;
            }
            int size = map.size();
            int index = 0;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("index", index);
                data.put("key", entry.getKey());
                data.put("first", index == 0);
                data.put("last", index == size - 1);
                stack.push(new ScopeFrame(entry.getValue(), data));
                try {
                    renderNodes(block.body(), stack, out);
                } finally {
                    stack.pop();
                }
                index++;
            }
            return;
        }

        List<Object> items = toList(target);
        if (items.isEmpty()) {
            renderNodes(block.inverse(), stack, out);
            return;
        }
        int size = items.size();
        for (int i = 0; i < size; i++) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("index", i);
            data.put("first", i == 0);
            data.put("last", i == size - 1);
            stack.push(new ScopeFrame(items.get(i), data));
            try {
                renderNodes(block.body(), stack, out);
            } finally {
                stack.pop();
            }
        }
    }

    private String renderSubBlock(List<Node> subNodes, Deque<ScopeFrame> stack, Object customCtx, Map<String, Object> dataVars) {
        if (subNodes.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean pushed = customCtx != stack.peek().context() || !dataVars.isEmpty();
        if (pushed) {
            stack.push(new ScopeFrame(customCtx, dataVars));
        }
        try {
            renderNodes(subNodes, stack, sb);
        } finally {
            if (pushed) {
                stack.pop();
            }
        }
        return sb.toString();
    }

    private List<Object> evalArgs(List<ArgToken> tokens, Deque<ScopeFrame> stack) {
        List<Object> res = new ArrayList<>(tokens.size());
        for (ArgToken token : tokens) {
            res.add(evalArg(token, stack));
        }
        return res;
    }

    private Map<String, Object> evalHash(Map<String, ArgToken> hashTokens, Deque<ScopeFrame> stack) {
        Map<String, Object> res = new LinkedHashMap<>();
        for (Map.Entry<String, ArgToken> entry : hashTokens.entrySet()) {
            res.put(entry.getKey(), evalArg(entry.getValue(), stack));
        }
        return res;
    }

    private Object evalArg(ArgToken token, Deque<ScopeFrame> stack) {
        if (token instanceof LiteralArg lit) {
            return lit.value();
        }
        if (token instanceof PathArg pathArg) {
            return resolvePath(pathArg.path(), stack);
        }
        return null;
    }

    private Object resolvePath(String rawPath, Deque<ScopeFrame> stack) {
        if (rawPath == null || rawPath.isEmpty()) {
            return null;
        }
        if (rawPath.equals("this") || rawPath.equals(".")) {
            return stack.peek().context();
        }
        if (rawPath.startsWith("@")) {
            String dataKey = rawPath.substring(1);
            for (ScopeFrame frame : stack) {
                if (frame.dataVars().containsKey(dataKey)) {
                    return frame.dataVars().get(dataKey);
                }
            }
            return null;
        }

        String path = rawPath;
        int parentLevels = 0;
        while (path.startsWith("../")) {
            parentLevels++;
            path = path.substring(3);
        }
        if (path.startsWith("this.")) {
            path = path.substring(5);
        }

        List<ScopeFrame> frames = new ArrayList<>(stack);
        if (parentLevels > 0) {
            if (parentLevels >= frames.size()) {
                return null;
            }
            return resolveInObject(frames.get(parentLevels).context(), path);
        }

        for (ScopeFrame frame : frames) {
            LookupResult found = lookupInObject(frame.context(), path);
            if (found.found()) {
                return found.value();
            }
        }
        return null;
    }

    private record LookupResult(boolean found, Object value) {
    }

    private static Object resolveInObject(Object root, String path) {
        if (path.isEmpty() || path.equals("this") || path.equals(".")) {
            return root;
        }
        return lookupInObject(root, path).value();
    }

    private static LookupResult lookupInObject(Object root, String path) {
        if (root == null) {
            return new LookupResult(false, null);
        }
        String[] parts = path.split("\\.");
        Object current = root;
        for (String part : parts) {
            if (current instanceof Map<?, ?> map) {
                if (!map.containsKey(part)) {
                    return new LookupResult(false, null);
                }
                current = map.get(part);
            } else {
                return new LookupResult(false, null);
            }
        }
        return new LookupResult(true, current);
    }

    static boolean isTruthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof CharSequence cs) {
            return !cs.isEmpty();
        }
        if (value instanceof Collection<?> c) {
            return !c.isEmpty();
        }
        if (value instanceof Map<?, ?> m) {
            return !m.isEmpty();
        }
        if (value instanceof Number n) {
            return n.doubleValue() != 0.0;
        }
        if (value.getClass().isArray()) {
            return Array.getLength(value) > 0;
        }
        return true;
    }

    private static List<Object> toList(Object target) {
        if (target == null) {
            return List.of();
        }
        if (target instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        if (target instanceof Iterable<?> iterable) {
            List<Object> out = new ArrayList<>();
            for (Object item : iterable) {
                out.add(item);
            }
            return out;
        }
        if (target.getClass().isArray()) {
            int len = Array.getLength(target);
            List<Object> out = new ArrayList<>(len);
            for (int i = 0; i < len; i++) {
                out.add(Array.get(target, i));
            }
            return out;
        }
        return List.of();
    }

    static String escapeHtml(String input) {
        StringBuilder sb = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
