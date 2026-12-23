package com.msp.prob.thompson;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ThompsonSamplingBanditTest {

    @Test
    void convergesStronglyTowardHigherRewardArm() {
        var bandit = new ThompsonSamplingBandit(List.of("A", "B"), new Random(42L));
        for (int i = 0; i < 40; i++) {
            bandit.recordOutcome("A", false);
            bandit.recordOutcome("B", true);
        }
        int bSelected = 0;
        for (int i = 0; i < 50; i++) {
            if ("B".equals(bandit.selectArm())) bSelected++;
        }
        assertTrue(bSelected >= 48);
        assertTrue(bandit.snapshot().get("B").posteriorMean() > 0.9);
    }

    @Test
    void rejectsEmptyArmsOrUnknownArm() {
        assertThrows(IllegalArgumentException.class, () -> new ThompsonSamplingBandit(List.of(), new Random(1)));
        var bandit = new ThompsonSamplingBandit(List.of("A"), new Random(1));
        assertThrows(IllegalArgumentException.class, () -> bandit.recordOutcome("Z", true));
    }

    @Test
    void startsWithUniformPriorMeanHalf() {
        var bandit = new ThompsonSamplingBandit(List.of("A"), new Random(1));
        assertEquals(0.5, bandit.snapshot().get("A").posteriorMean(), 1e-9);
    }
}
