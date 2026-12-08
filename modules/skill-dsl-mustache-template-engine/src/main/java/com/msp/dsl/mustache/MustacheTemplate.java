package com.msp.dsl.mustache;

import java.lang.reflect.Array;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Compiled, immutable, thread-safe Mustache template AST.
 */
public final class MustacheTemplate {

    sealed interface Node permits TextNode, VariableNode, SectionNode {
    }

    record TextNode(String text) implements Node {
    }

    record VariableNode(String key, boolean htmlEscaped) implements Node {
    }

    record SectionNode(String key, boolean inverted, List<Node> children) implements Node {
        SectionNode {
            children = List.copyOf(children);
        }
    }

    private final List<Node> rootNodes;

    MustacheTemplate(List<Node> rootNodes) {
        this.rootNodes = List.copyOf(rootNodes);
    }

    /**
     * Renders this compiled template against the supplied root context (typically a {@link Map}).
     */
    public String render(Object context) {
        StringBuilder out = new StringBuilder();
        Deque<Object> stack = new ArrayDeque<>();
        if (context != null) {
            stack.push(context);
        }
        renderNodes(rootNodes, stack, out);
        return out.toString();
    }

    private void renderNodes(List<Node> nodes, Deque<Object> stack, StringBuilder out) {
        for (Node node : nodes) {
            switch (node) {
                case TextNode text -> out.append(text.text());
                case VariableNode var -> {
                    Object value = resolve(var.key(), stack);
                    if (value != null) {
                        String rendered = String.valueOf(value);
                        out.append(var.htmlEscaped() ? MustacheEngine.escapeHtml(rendered) : rendered);
                    }
                }
                case SectionNode section -> renderSection(section, stack, out);
            }
        }
    }

    private void renderSection(SectionNode section, Deque<Object> stack, StringBuilder out) {
        Object value = resolve(section.key(), stack);
        boolean truthy = isTruthy(value);

        if (section.inverted()) {
            if (!truthy) {
                renderNodes(section.children(), stack, out);
            }
            return;
        }

        if (!truthy) {
            return;
        }

        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item != null) {
                    stack.push(item);
                    renderNodes(section.children(), stack, out);
                    stack.pop();
                } else {
                    renderNodes(section.children(), stack, out);
                }
            }
        } else if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                Object item = Array.get(value, i);
                if (item != null) {
                    stack.push(item);
                    renderNodes(section.children(), stack, out);
                    stack.pop();
                } else {
                    renderNodes(section.children(), stack, out);
                }
            }
        } else if (value instanceof Map<?, ?>) {
            stack.push(value);
            renderNodes(section.children(), stack, out);
            stack.pop();
        } else {
            // Truthy scalar (e.g. Boolean.TRUE, non-empty String, Number)
            renderNodes(section.children(), stack, out);
        }
    }

    private static Object resolve(String key, Deque<Object> stack) {
        if (".".equals(key)) {
            return stack.peek();
        }
        String[] parts = key.split("\\.");
        for (Object frame : stack) {
            Object current = lookupInFrame(frame, parts[0]);
            if (current == NOT_FOUND) {
                continue;
            }
            for (int i = 1; i < parts.length; i++) {
                if (current == null) {
                    return null;
                }
                current = lookupInFrame(current, parts[i]);
                if (current == NOT_FOUND) {
                    return null;
                }
            }
            return current;
        }
        return null;
    }

    private static final Object NOT_FOUND = new Object();

    private static Object lookupInFrame(Object frame, String segment) {
        if (frame instanceof Map<?, ?> map) {
            if (map.containsKey(segment)) {
                return map.get(segment);
            }
            return NOT_FOUND;
        }
        return NOT_FOUND;
    }

    private static boolean isTruthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Collection<?> c) {
            return !c.isEmpty();
        }
        if (value instanceof Iterable<?> it) {
            return it.iterator().hasNext();
        }
        if (value.getClass().isArray()) {
            return Array.getLength(value) > 0;
        }
        if (value instanceof CharSequence cs) {
            return cs.length() > 0;
        }
        return true;
    }
}
