package com.msp.http.mediatype;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MediaTypeMatcherParserTest {

    @Test
    void parsesMediaTypeWithQuotedParameters() {
        var mt = MediaTypeMatcherParser.parse("Text/HTML; Charset=\"utf-8\"; q=0.8");
        assertEquals("text", mt.type());
        assertEquals("html", mt.subtype());
        assertEquals("utf-8", mt.parameters().get("charset"));
        assertEquals(0.8, mt.quality(), 1e-6);
    }

    @Test
    void matchesWildcardsAndNegotiatesByQualityAndSpecificity() {
        var best = MediaTypeMatcherParser.negotiate(
                "text/*;q=0.5, application/json;q=0.9, */*;q=0.1",
                List.of("text/plain", "application/json")).orElseThrow();
        assertEquals("application/json", best.toString());
    }

    @Test
    void rejectsZeroQualityOrInvalidSyntax() {
        assertTrue(MediaTypeMatcherParser.negotiate("application/xml;q=0", List.of("application/xml")).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> MediaTypeMatcherParser.parse("invalid-mime"));
    }
}
