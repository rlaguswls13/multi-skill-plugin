package com.msp.prob.ucb1;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Ucb1BanditSelectorTest {

    @Test
    void exploresEveryArmOnceThenConvergesToBestArm() {
        var ucb = new Ucb1BanditSelector(List.of("v1", "v2", "v3"));
        assertEquals("v1", ucb.selectArm());
        ucb.recordReward("v1", 0.2);
        assertEquals("v2", ucb.selectArm());
        ucb.recordReward("v2", 0.9);
        assertEquals("v3", ucb.selectArm());
        ucb.recordReward("v3", 0.4);

        for (int i = 0; i < 150; i++) {
            String arm = ucb.selectArm();
            double r = switch (arm) {
                case "v1" -> 0.2;
                case "v2" -> 0.9;
                default -> 0.4;
            };
            ucb.recordReward(arm, r);
        }
        var scores = ucb.scores();
        assertTrue(scores.get("v2").pulls() > scores.get("v1").pulls());
        assertTrue(scores.get("v2").pulls() > scores.get("v3").pulls());
    }

    @Test
    void unpulledArmHasInfiniteUcbScore() {
        var ucb = new Ucb1BanditSelector(List.of("a", "b"));
        assertEquals(Double.POSITIVE_INFINITY, ucb.scores().get("a").ucbScore());
    }

    @Test
    void rejectsInvalidArgs() {
        assertThrows(IllegalArgumentException.class, () -> new Ucb1BanditSelector(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Ucb1BanditSelector(List.of("a"), 0.0));
        var ucb = new Ucb1BanditSelector(List.of("a"));
        assertThrows(IllegalArgumentException.class, () -> ucb.recordReward("missing", 1.0));
    }
}
