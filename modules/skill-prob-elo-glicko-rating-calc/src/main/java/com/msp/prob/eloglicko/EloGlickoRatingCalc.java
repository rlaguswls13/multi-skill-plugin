package com.msp.prob.eloglicko;

import java.util.List;

/**
 * Elo and Glicko-1 matchmaking/ranking rating update calculator.
 */
public final class EloGlickoRatingCalc {

    private static final double Q = Math.log(10.0) / 400.0;

    public record EloPair(double ratingA, double ratingB) {
    }

    public record GlickoRating(double rating, double rd) {
    }

    public record GlickoMatch(double opponentRating, double opponentRd, double score) {
    }

    private EloGlickoRatingCalc() {
    }

    public static double expectedEloScore(double ratingA, double ratingB) {
        return 1.0 / (1.0 + Math.pow(10.0, (ratingB - ratingA) / 400.0));
    }

    public static EloPair updateElo(double ratingA, double ratingB, double scoreA, double kFactor) {
        if (kFactor <= 0) throw new IllegalArgumentException("kFactor must be > 0");
        double expA = expectedEloScore(ratingA, ratingB);
        double expB = 1.0 - expA;
        double newA = ratingA + kFactor * (scoreA - expA);
        double newB = ratingB + kFactor * ((1.0 - scoreA) - expB);
        return new EloPair(newA, newB);
    }

    public static GlickoRating updateGlicko1(GlickoRating player, List<GlickoMatch> matches) {
        if (matches == null || matches.isEmpty()) {
            return player;
        }
        double d2Inv = 0.0;
        double deltaSum = 0.0;
        for (GlickoMatch m : matches) {
            double g = 1.0 / Math.sqrt(1.0 + 3.0 * Q * Q * m.opponentRd() * m.opponentRd() / (Math.PI * Math.PI));
            double e = 1.0 / (1.0 + Math.pow(10.0, -g * (player.rating() - m.opponentRating()) / 400.0));
            d2Inv += Q * Q * g * g * e * (1.0 - e);
            deltaSum += g * (m.score() - e);
        }
        double rd2Inv = 1.0 / (player.rd() * player.rd());
        double newRd = Math.sqrt(1.0 / (rd2Inv + d2Inv));
        double newRating = player.rating() + (Q / (rd2Inv + d2Inv)) * deltaSum;
        return new GlickoRating(newRating, newRd);
    }
}
