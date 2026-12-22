package com.msp.prob.epsgreedy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EpsilonGreedyBanditTest {

    @Test
    void convergesToBestArmUnderLowEpsilon() {
        var bandit = new EpsilonGreedyBandit(List.of("A", "B", "C"), 0.1, new Random(7L));
        for (int i = 0; i < 300; i++) {
            String arm = bandit.selectArm();
            double reward = switch (arm) {
                case "A" -> 0.1;
                case "B" -> 0.8;
                default -> 0.3;
            };
            bandit.recordReward(arm, reward);
        }
        assertEquals("B", bandit.bestArm());
        assertTrue(bandit.snapshot().get("B").pulls() > 200);
    }

    @Test
    void zeroEpsilonAlwaysExploitsBestArm() {
        var bandit = new EpsilonGreedyBandit(List.of("X", "Y"), 0.0, new Random(1L));
        bandit.recordReward("X", 0.2);
        bandit.recordReward("Y", 0.9);
        for (int i = 0; i < 10; i++) {
            assertEquals("Y", bandit.selectArm());
        }
    }

    @Test
    void rejectsInvalidConfigOrUnknownArm() {
        assertThrows(IllegalArgumentException.class, () -> new EpsilonGreedyBandit(List.of(), 0.1, new Random()));
        assertThrows(IllegalArgumentException.class, () -> new EpsilonGreedyBandit(List.of("A"), 1.5, new Random()));
        var b = new EpsilonGreedyBandit(List.of("A"), 0.1, new Random());
        assertThrows(IllegalArgumentException.class, () -> b.recordReward("Z", 1.0));
    }
}
