package com.msp.sys.clitree;

import java.util.List;
import java.util.Objects;

/**
 * Renders hierarchical trees (directories, dependency graphs, org charts) using clean
 * Unicode box-drawing ({@code ├──}, {@code └──}) or plain ASCII connectors.
 */
public final class CliTreeVisualizer {

    public enum Style {
        UNICODE("├── ", "└── ", "│   ", "    "),
        ASCII("|-- ", "\\-- ", "|   ", "    ");

        final String mid;
        final String last;
        final String pipe;
        final String blank;

        Style(String mid, String last, String pipe, String blank) {
            this.mid = mid;
            this.last = last;
            this.pipe = pipe;
            this.blank = blank;
        }
    }

    public record TreeNode(String label, List<TreeNode> children) {
        public TreeNode {
            Objects.requireNonNull(label, "label cannot be null");
            children = children == null ? List.of() : List.copyOf(children);
        }

        public static TreeNode leaf(String label) {
            return new TreeNode(label, List.of());
        }
    }

    private CliTreeVisualizer() {}

    public static String render(TreeNode root, Style style) {
        Objects.requireNonNull(root, "root cannot be null");
        Objects.requireNonNull(style, "style cannot be null");
        StringBuilder sb = new StringBuilder();
        sb.append(root.label()).append('\n');
        renderChildren(root.children(), "", style, sb);
        return sb.toString();
    }

    private static void renderChildren(List<TreeNode> children, String prefix, Style style, StringBuilder sb) {
        for (int i = 0; i < children.size(); i++) {
            TreeNode child = children.get(i);
            boolean isLast = (i == children.size() - 1);
            sb.append(prefix).append(isLast ? style.last : style.mid).append(child.label()).append('\n');
            if (!child.children().isEmpty()) {
                renderChildren(child.children(), prefix + (isLast ? style.blank : style.pipe), style, sb);
            }
        }
    }
}
