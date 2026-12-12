package com.msp.val.specdsl;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable node in a {@link Specification} evaluation explanation tree.
 */
public record EvaluationNode(
        String name,
        String operator,
        boolean satisfied,
        String reason,
        List<EvaluationNode> children
) {
    public EvaluationNode {
        name = name == null ? "" : name;
        operator = operator == null ? "LEAF" : operator;
        reason = reason == null ? "" : reason;
        children = children == null ? List.of() : List.copyOf(children);
    }

    /**
     * Collects failure reasons from unsatisfied leaf nodes (or negated nodes whose negation failed).
     */
    public List<String> unsatisfiedReasons() {
        List<String> reasons = new ArrayList<>();
        collectUnsatisfied(this, reasons);
        return List.copyOf(reasons);
    }

    private static void collectUnsatisfied(EvaluationNode node, List<String> out) {
        if (node.satisfied()) {
            return;
        }
        if (node.children().isEmpty() || "NOT".equals(node.operator())) {
            out.add(node.reason().isBlank() ? node.name() : node.reason());
            return;
        }
        for (EvaluationNode child : node.children()) {
            collectUnsatisfied(child, out);
        }
    }

    /**
     * Renders this explanation tree as a readable multi-line indented summary.
     */
    public String formatTree() {
        StringBuilder sb = new StringBuilder();
        appendFormatted(this, 0, sb);
        return sb.toString().stripTrailing();
    }

    private static void appendFormatted(EvaluationNode node, int depth, StringBuilder sb) {
        sb.append("  ".repeat(depth))
                .append(node.satisfied() ? "[PASS] " : "[FAIL] ")
                .append(node.operator())
                .append(": ")
                .append(node.name());
        if (!node.reason().isBlank()) {
            sb.append(" -> ").append(node.reason());
        }
        sb.append('\n');
        for (EvaluationNode child : node.children()) {
            appendFormatted(child, depth + 1, sb);
        }
    }
}
