package com.msp.http.acceptlang;

import com.msp.http.acceptlang.NegotiationResult.MatchType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AcceptLanguageNegotiatorTest {

    @Test
    void negotiateExactMatchByHighestQuality() {
        NegotiationResult result = AcceptLanguageNegotiator.negotiate(
                "en-US;q=0.7, ko-KR;q=0.95, ja-JP;q=0.8",
                List.of("en-US", "ko-KR", "ja-JP"),
                "en-US"
        );

        assertEquals("ko-KR", result.matchedLocale());
        assertEquals(0.95, result.quality(), 0.0001);
        assertEquals(MatchType.EXACT, result.matchType());
        assertEquals("ko-KR", result.matchedRange());
    }

    @Test
    void negotiatePrefixFallbackBothDirections() {
        // ko-KR -> ko
        NegotiationResult specificToGeneral = AcceptLanguageNegotiator.negotiate(
                "ko-KR, en-US;q=0.8",
                List.of("en", "ko"),
                "en"
        );
        assertEquals("ko", specificToGeneral.matchedLocale());
        assertEquals(MatchType.PREFIX_FALLBACK, specificToGeneral.matchType());

        // zh-Hans-CN -> zh-Hans
        NegotiationResult multiSubtag = AcceptLanguageNegotiator.negotiate(
                "zh-Hans-CN;q=0.9, en;q=0.5",
                List.of("zh-Hans", "en"),
                "en"
        );
        assertEquals("zh-Hans", multiSubtag.matchedLocale());
        assertEquals(MatchType.PREFIX_FALLBACK, multiSubtag.matchType());

        // ja -> ja-JP
        NegotiationResult generalToSpecific = AcceptLanguageNegotiator.negotiate(
                "ja;q=0.9",
                List.of("en-US", "ja-JP"),
                "en-US"
        );
        assertEquals("ja-JP", generalToSpecific.matchedLocale());
        assertEquals(MatchType.PREFIX_FALLBACK, generalToSpecific.matchType());
    }

    @Test
    void negotiateWildcardAndRespectZeroQualityExclusions() {
        NegotiationResult result = AcceptLanguageNegotiator.negotiate(
                "en;q=0, *;q=0.5",
                List.of("en-US", "ko-KR", "ja-JP"),
                "en-US"
        );

        assertEquals("ko-KR", result.matchedLocale());
        assertEquals(MatchType.WILDCARD, result.matchType());
        assertEquals(0.5, result.quality(), 0.0001);
    }

    @Test
    void missingOrUnmatchedHeaderFallsBackToDefault() {
        NegotiationResult blank = AcceptLanguageNegotiator.negotiate(
                null, List.of("ko", "en"), "en");
        assertEquals("en", blank.matchedLocale());
        assertEquals(MatchType.DEFAULT_FALLBACK, blank.matchType());

        NegotiationResult unmatched = AcceptLanguageNegotiator.negotiate(
                "fr-FR, de-DE;q=0.8", List.of("ko", "en"), "en");
        assertEquals("en", unmatched.matchedLocale());
        assertEquals(MatchType.DEFAULT_FALLBACK, unmatched.matchType());
    }

    @Test
    void tiesPreserveOriginalHeaderOrder() {
        List<LanguageRange> parsed = AcceptLanguageParser.parse("de;q=0.8, ko;q=0.8, ja;q=0.8");
        assertEquals(List.of("de", "ko", "ja"), parsed.stream().map(LanguageRange::tag).toList());

        String best = AcceptLanguageNegotiator.negotiateBestLocale(
                "de;q=0.8, ko;q=0.8, ja;q=0.8",
                List.of("ja", "ko", "de"),
                "en"
        );
        assertEquals("de", best);
    }

    @Test
    void invalidQualityOrTagThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> AcceptLanguageParser.parse("en;q=1.5"));
        assertThrows(IllegalArgumentException.class, () -> AcceptLanguageParser.parse("en;q=-0.2"));
        assertThrows(IllegalArgumentException.class, () -> AcceptLanguageParser.parse("en;q=0.1234"));
        assertThrows(IllegalArgumentException.class, () -> AcceptLanguageParser.parse("en;q=abc"));
        assertThrows(IllegalArgumentException.class, () -> AcceptLanguageParser.parse("invalid_tag!"));
        assertThrows(IllegalArgumentException.class, () ->
                AcceptLanguageNegotiator.negotiate("en", List.of(), "en"));
    }
}
