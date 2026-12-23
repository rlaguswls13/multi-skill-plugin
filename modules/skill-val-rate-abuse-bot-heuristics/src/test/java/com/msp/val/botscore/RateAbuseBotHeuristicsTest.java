package com.msp.val.botscore;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RateAbuseBotHeuristicsTest {

    @Test
    void flagsAutomatedScraperWithFastCadence() {
        var res = RateAbuseBotHeuristics.assess(
                new RateAbuseBotHeuristics.RequestSignal("python-requests/2.31", Map.of(), 10), 60);
        assertTrue(res.likelyBot());
        assertTrue(res.riskScore() >= 80);
    }

    @Test
    void allowsNormalBrowserTraffic() {
        var res = RateAbuseBotHeuristics.assess(
                new RateAbuseBotHeuristics.RequestSignal(
                        "Mozilla/5.0 Chrome/120.0", Map.of("Accept-Language", "ko-KR"), 800), 60);
        assertFalse(res.likelyBot());
        assertEquals(0, res.riskScore());
    }

    @Test
    void flagsMissingUserAgent() {
        var res = RateAbuseBotHeuristics.assess(
                new RateAbuseBotHeuristics.RequestSignal("", Map.of(), 500), 50);
        assertTrue(res.likelyBot());
        assertTrue(res.triggeredSignals().contains("MISSING_USER_AGENT"));
    }
}
