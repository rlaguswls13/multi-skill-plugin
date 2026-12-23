package com.msp.val.botscore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 HTTP request bot/scraper heuristic risk scorer.
 */
public final class RateAbuseBotHeuristics {

    private static final List<String> AUTOMATION_UA_TOKENS = List.of(
            "curl/", "python-requests", "scrapy", "headlesschrome", "phantomjs", "wget/", "go-http-client");

    public record RequestSignal(String userAgent, Map<String, String> headers, long minInterRequestMillis) {
    }

    public record BotRiskAssessment(int riskScore, boolean likelyBot, List<String> triggeredSignals) {
    }

    private RateAbuseBotHeuristics() {
    }

    public static BotRiskAssessment assess(RequestSignal signal, int botThreshold) {
        Objects.requireNonNull(signal, "signal must not be null");
        int score = 0;
        List<String> reasons = new ArrayList<>();

        String ua = signal.userAgent();
        if (ua == null || ua.isBlank()) {
            score += 45;
            reasons.add("MISSING_USER_AGENT");
        } else {
            String lower = ua.toLowerCase(Locale.ROOT);
            for (String token : AUTOMATION_UA_TOKENS) {
                if (lower.contains(token)) {
                    score += 50;
                    reasons.add("AUTOMATION_UA:" + token);
                    break;
                }
            }
        }

        Map<String, String> hdrs = signal.headers() == null ? Map.of() : signal.headers();
        boolean hasAcceptLang = hdrs.keySet().stream().anyMatch(k -> k.equalsIgnoreCase("Accept-Language"));
        if (!hasAcceptLang) {
            score += 20;
            reasons.add("MISSING_ACCEPT_LANGUAGE");
        }
        if (signal.minInterRequestMillis() >= 0 && signal.minInterRequestMillis() < 50) {
            score += 35;
            reasons.add("SUPERHUMAN_CADENCE");
        }
        score = Math.min(100, score);
        return new BotRiskAssessment(score, score >= botThreshold, List.copyOf(reasons));
    }
}
