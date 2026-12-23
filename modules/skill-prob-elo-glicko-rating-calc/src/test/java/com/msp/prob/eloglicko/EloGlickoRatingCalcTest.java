package com.msp.prob.eloglicko;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EloGlickoRatingCalcTest {

    @Test
    void updatesEloSymmetricallyForEqualPlayers() {
        var res = EloGlickoRatingCalc.updateElo(1500.0, 1500.0, 1.0, 32.0);
        assertEquals(1516.0, res.ratingA(), 1e-9);
        assertEquals(1484.0, res.ratingB(), 1e-9);
    }

    @Test
    void updatesGlicko1RatingAndReducesRd() {
        var player = new EloGlickoRatingCalc.GlickoRating(1500.0, 200.0);
        var updated = EloGlickoRatingCalc.updateGlicko1(player, List.of(
                new EloGlickoRatingCalc.GlickoMatch(1400.0, 30.0, 1.0),
                new EloGlickoRatingCalc.GlickoMatch(1550.0, 100.0, 0.0),
                new EloGlickoRatingCalc.GlickoMatch(1700.0, 300.0, 0.0)
        ));
        assertTrue(updated.rd() < 200.0);
        assertEquals(1464.0, updated.rating(), 5.0);
    }

    @Test
    void rejectsNonPositiveKFactor() {
        assertThrows(IllegalArgumentException.class, () -> EloGlickoRatingCalc.updateElo(1500, 1500, 0.5, 0));
    }
}
