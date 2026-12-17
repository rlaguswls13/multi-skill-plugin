package com.msp.obs.calltree;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Pure Java scoped hierarchical method call-tree profiler.
 * Tracks nested {@link AutoCloseable} scopes, total/self nanoseconds, and renders an indented call tree.
 */
public final class MethodCallTreeProfiler {

    public static final class CallNode {
        private final String name;
        private final long startNanos;
        private long durationNanos;
        private final List<CallNode> children = new ArrayList<>();

        CallNode(String name, long startNanos) {
            this.name = name;
            this.startNanos = startNanos;
        }

        public String name() { return name; }
        public long durationNanos() { return durationNanos; }
        public List<CallNode> children() { return List.copyOf(children); }

        public long selfTimeNanos() {
            long childSum = 0L;
            for (CallNode c : children) childSum += c.durationNanos;
            return Math.max(0L, durationNanos - childSum);
        }
    }

    public interface Scope extends AutoCloseable {
        @Override void close();
    }

    private final LongSupplier nanoClock;
    private final Deque<CallNode> activeStack = new ArrayDeque<>();
    private final List<CallNode> roots = new ArrayList<>();

    public MethodCallTreeProfiler(LongSupplier nanoClock) {
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
    }

    public MethodCallTreeProfiler() {
        this(System::nanoTime);
    }

    public Scope enter(String methodName) {
        if (methodName == null || methodName.isBlank()) throw new IllegalArgumentException("methodName blank");
        CallNode node = new CallNode(methodName, nanoClock.getAsLong());
        if (activeStack.isEmpty()) {
            roots.add(node);
        } else {
            activeStack.peek().children.add(node);
        }
        activeStack.push(node);
        return () -> {
            if (activeStack.isEmpty() || activeStack.peek() != node) {
                throw new IllegalStateException("Mismatched profiler scope close for " + methodName);
            }
            activeStack.pop();
            node.durationNanos = Math.max(0L, nanoClock.getAsLong() - node.startNanos);
        };
    }

    public List<CallNode> roots() {
        return List.copyOf(roots);
    }

    public String renderTree() {
        StringBuilder sb = new StringBuilder();
        for (CallNode root : roots) {
            renderNode(root, 0, sb);
        }
        return sb.toString();
    }

    private static void renderNode(CallNode node, int depth, StringBuilder sb) {
        sb.append("  ".repeat(depth))
                .append(node.name())
                .append(" total=").append(node.durationNanos()).append("ns")
                .append(" self=").append(node.selfTimeNanos()).append("ns\n");
        for (CallNode child : node.children()) {
            renderNode(child, depth + 1, sb);
        }
    }
}
