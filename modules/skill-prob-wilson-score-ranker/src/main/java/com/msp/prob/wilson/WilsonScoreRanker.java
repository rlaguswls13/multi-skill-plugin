package com.msp.prob.wilson;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Wilson Score confidence interval calculator (Edwin B. Wilson, 1927) and ranking comparator
 * for sorting reviews, comments, products, and upvote/downvote items without small-sample bias.
 *
 * <p>Ranking by the lower bound of the Wilson confidence interval naturally ranks an item with
 * 95/100 positive votes above an item with 2/2 positive votes, solving the classic cold-start
 * ranking problem.
 */
public final class WilsonScoreRanker {

    /** 90% two-sided confidence interval z-score ({@code Phi^-1(0.95)}). */
    public static final double Z_90 = 1.6448536269514722;

    /** 95% two-sided confidence interval z-score ({@code Phi^-1(0.975)}). */
    public static final double Z_95 = 1.959963984540054;

    /** 99% two-sided confidence interval z-score ({@code Phi^-1(0.995)}). */
    public static final double Z_99 = 2.5758293035489004;

    private static final Comparator<WilsonInterval> INTERVAL_COMPARATOR = Comparator
            .comparingDouble(WilsonInterval::lowerBound).reversed()
            .thenComparing(Comparator.comparingDouble(WilsonInterval::upperBound).reversed())
            .thenComparing(Comparator.comparingLong(WilsonInterval::total).reversed());

    private WilsonScoreRanker() {
    }

    /**
     * Computes the Wilson Score confidence interval for {@code positives} and {@code negatives}
     * at the specified normal quantile {@code zScore}.
     */
    public static WilsonInterval interval(long positives, long negatives, double zScore) {
        if (positives < 0L) {
            throw new IllegalArgumentException("positives must be >= 0, got: " + positives);
        }
        if (negatives < 0L) {
            throw new IllegalArgumentException("negatives must be >= 0, got: " + negatives);
        }
        if (!Double.isFinite(zScore) || zScore <= 0.0) {
            throw new IllegalArgumentException("zScore must be finite and > 0, got: " + zScore);
        }

        long total = Math.addExact(positives, negatives);
        if (total == 0L) {
            return new WilsonInterval(0L, 0L, zScore, 0.0, 0.0, 1.0);
        }

        double n = (double) total;
        double phat = (double) positives / n;
        double z2 = zScore * zScore;
        double denom = 1.0 + z2 / n;
        double center = (phat + z2 / (2.0 * n)) / denom;
        double margin = (zScore * Math.sqrt((phat * (1.0 - phat) + z2 / (4.0 * n)) / n)) / denom;

        double lower = Math.max(0.0, center - margin);
        double upper = Math.min(1.0, center + margin);
        return new WilsonInterval(positives, negatives, zScore, phat, lower, upper);
    }

    /**
     * Computes the 95% confidence Wilson interval ({@link #Z_95}).
     */
    public static WilsonInterval interval95(long positives, long negatives) {
        return interval(positives, negatives, Z_95);
    }

    /**
     * Computes the 99% confidence Wilson interval ({@link #Z_99}).
     */
    public static WilsonInterval interval99(long positives, long negatives) {
        return interval(positives, negatives, Z_99);
    }

    /**
     * Convenience method returning only the Wilson lower bound.
     */
    public static double lowerBound(long positives, long negatives, double zScore) {
        return interval(positives, negatives, zScore).lowerBound();
    }

    /**
     * Convenience method returning only the Wilson upper bound.
     */
    public static double upperBound(long positives, long negatives, double zScore) {
        return interval(positives, negatives, zScore).upperBound();
    }

    /**
     * Comparator ordering {@link WilsonInterval} descending by {@code lowerBound},
     * breaking ties by {@code upperBound} descending then {@code total} descending.
     */
    public static Comparator<WilsonInterval> intervalComparator() {
        return INTERVAL_COMPARATOR;
    }

    /**
     * Comparator ordering {@link RankedItem} descending by Wilson lower bound.
     */
    public static <T> Comparator<RankedItem<T>> rankedItemComparator() {
        return Comparator.comparing(RankedItem::interval, INTERVAL_COMPARATOR);
    }

    /**
     * Ranks a list of {@link VoteEntry} items descending by their Wilson lower bound.
     */
    public static <T> List<RankedItem<T>> rank(List<VoteEntry<T>> entries, double zScore) {
        Objects.requireNonNull(entries, "entries must not be null");
        if (!Double.isFinite(zScore) || zScore <= 0.0) {
            throw new IllegalArgumentException("zScore must be finite and > 0, got: " + zScore);
        }
        List<RankedItem<T>> ranked = new ArrayList<>(entries.size());
        for (VoteEntry<T> entry : entries) {
            Objects.requireNonNull(entry, "entry must not be null");
            WilsonInterval wi = interval(entry.positives(), entry.negatives(), zScore);
            ranked.add(new RankedItem<>(entry.item(), wi));
        }
        ranked.sort(rankedItemComparator());
        return List.copyOf(ranked);
    }
}
