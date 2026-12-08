package com.msp.text.bktree;

/**
 * A fuzzy search match returned by {@link BkTree}, ordered by edit distance ascending
 * and then lexicographically by {@code term}.
 */
public record BkTreeMatch(String term, int distance) implements Comparable<BkTreeMatch> {

    @Override
    public int compareTo(BkTreeMatch other) {
        int cmp = Integer.compare(this.distance, other.distance);
        if (cmp != 0) {
            return cmp;
        }
        return this.term.compareTo(other.term);
    }
}
