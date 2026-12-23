package com.msp.text.llmtoken;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LlmTokenBudgetEstimatorTest {

    @Test
    void weightsKoreanTextHigherThanSameLengthAscii() {
        int en = LlmTokenBudgetEstimator.estimateTokens("abcdefghij");
        int ko = LlmTokenBudgetEstimator.estimateTokens("가나다라마바사아자차");
        assertTrue(ko > en);
    }

    @Test
    void evaluatesBudgetWithReservedOutputTokens() {
        var rep = LlmTokenBudgetEstimator.evaluate("hello world", 100, 20);
        assertEquals(80, rep.maxTokens());
        assertTrue(rep.withinBudget());
        assertTrue(rep.remainingTokens() > 0);
    }

    @Test
    void truncatesTextToFitWithinTokenBudget() {
        String longText = "token budget test ".repeat(100);
        String cut = LlmTokenBudgetEstimator.truncateToBudget(longText, 30);
        assertTrue(LlmTokenBudgetEstimator.estimateTokens(cut) <= 30);
        assertFalse(cut.isEmpty());
    }
}
