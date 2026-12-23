package com.msp.text.llmtoken;

/**
 * Pure Java 21 heuristic LLM token budget estimator supporting ASCII, CJK/Hangul, and code/symbol weighting.
 */
public final class LlmTokenBudgetEstimator {

    public record BudgetReport(int estimatedTokens, int maxTokens, boolean withinBudget, int remainingTokens, double usageRatio) {}

    private LlmTokenBudgetEstimator() {}

    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) return 0;
        double tokens = 0.0;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp)) {
                tokens += 0.12;
            } else if (isCjkOrHangul(cp)) {
                tokens += 1.25;
            } else if (cp < 128 && (Character.isLetterOrDigit(cp))) {
                tokens += 0.25;
            } else if (cp < 128) {
                tokens += 0.55;
            } else {
                tokens += 1.5;
            }
        }
        return Math.max(1, (int) Math.ceil(tokens));
    }

    public static BudgetReport evaluate(String text, int maxTokens, int reserveOutputTokens) {
        if (maxTokens <= 0 || reserveOutputTokens < 0 || reserveOutputTokens >= maxTokens) {
            throw new IllegalArgumentException("Invalid token budget limits");
        }
        int effectiveMax = maxTokens - reserveOutputTokens;
        int est = estimateTokens(text);
        return new BudgetReport(est, effectiveMax, est <= effectiveMax, effectiveMax - est, (double) est / effectiveMax);
    }

    public static String truncateToBudget(String text, int maxTokens) {
        if (text == null || text.isEmpty() || maxTokens <= 0) return "";
        if (estimateTokens(text) <= maxTokens) return text;
        int lo = 0, hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (estimateTokens(text.substring(0, mid)) <= maxTokens) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, lo);
    }

    private static boolean isCjkOrHangul(int cp) {
        return (cp >= 0xAC00 && cp <= 0xD7AF)
                || (cp >= 0x1100 && cp <= 0x11FF)
                || (cp >= 0x3130 && cp <= 0x318F)
                || (cp >= 0x4E00 && cp <= 0x9FFF)
                || (cp >= 0x3040 && cp <= 0x30FF);
    }
}
