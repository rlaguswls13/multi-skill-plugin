package com.msp.ds.rope;

import java.util.Objects;

/**
 * Immutable binary-tree Rope data structure for efficient large-string concat, split, insert, and delete.
 */
public final class ImmutableRope {

    private final String leaf;
    private final ImmutableRope left;
    private final ImmutableRope right;
    private final int weight;
    private final int length;

    private ImmutableRope(String leaf) {
        this.leaf = leaf;
        this.left = null;
        this.right = null;
        this.weight = leaf.length();
        this.length = leaf.length();
    }

    private ImmutableRope(ImmutableRope left, ImmutableRope right) {
        this.leaf = null;
        this.left = left;
        this.right = right;
        this.weight = left.length;
        this.length = left.length + right.length;
    }

    public static ImmutableRope of(String text) {
        return new ImmutableRope(Objects.requireNonNull(text, "text must not be null"));
    }

    public int length() {
        return length;
    }

    public ImmutableRope concat(ImmutableRope other) {
        Objects.requireNonNull(other, "other must not be null");
        if (this.length == 0) return other;
        if (other.length == 0) return this;
        return new ImmutableRope(this, other);
    }

    public char charAt(int index) {
        if (index < 0 || index >= length) throw new IndexOutOfBoundsException("Index: " + index);
        if (leaf != null) return leaf.charAt(index);
        if (index < weight) return left.charAt(index);
        return right.charAt(index - weight);
    }

    public ImmutableRope[] split(int index) {
        if (index < 0 || index > length) throw new IndexOutOfBoundsException("Split index: " + index);
        if (index == 0) return new ImmutableRope[]{of(""), this};
        if (index == length) return new ImmutableRope[]{this, of("")};
        if (leaf != null) {
            return new ImmutableRope[]{of(leaf.substring(0, index)), of(leaf.substring(index))};
        }
        if (index < weight) {
            ImmutableRope[] leftSplit = left.split(index);
            return new ImmutableRope[]{leftSplit[0], leftSplit[1].concat(right)};
        } else if (index > weight) {
            ImmutableRope[] rightSplit = right.split(index - weight);
            return new ImmutableRope[]{left.concat(rightSplit[0]), rightSplit[1]};
        } else {
            return new ImmutableRope[]{left, right};
        }
    }

    public ImmutableRope insert(int index, String text) {
        ImmutableRope[] parts = split(index);
        return parts[0].concat(of(text)).concat(parts[1]);
    }

    public ImmutableRope delete(int start, int end) {
        if (start < 0 || end < start || end > length) throw new IndexOutOfBoundsException();
        ImmutableRope[] first = split(start);
        ImmutableRope[] second = first[1].split(end - start);
        return first[0].concat(second[1]);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(length);
        appendTo(sb);
        return sb.toString();
    }

    private void appendTo(StringBuilder sb) {
        if (leaf != null) sb.append(leaf);
        else {
            left.appendTo(sb);
            right.appendTo(sb);
        }
    }
}
