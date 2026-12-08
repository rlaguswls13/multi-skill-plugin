package com.msp.http.acceptenc;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AcceptEncodingNegotiatorTest {

    @Test
    void selectsHighestQualityEncodingAndBreaksTiesByServerPreference() {
        List<String> server = List.of("zstd", "br", "gzip", "deflate", "identity");

        // All equal q=1.0 -> server prefers zstd first
        EncodingNegotiationResult r1 = AcceptEncodingNegotiator.negotiate("gzip, deflate, br, zstd", server);
        assertTrue(r1.acceptable());
        assertEquals(Optional.of("zstd"), r1.selectedEncoding());
        assertEquals(EncodingNegotiationResult.MatchType.EXACT, r1.matchType());
        assertEquals(Optional.of("zstd"), r1.toContentEncodingHeader());

        // Client explicitly prefers br (q=1.0) over zstd (q=0.8)
        EncodingNegotiationResult r2 = AcceptEncodingNegotiator.negotiate("zstd;q=0.8, br;q=1.0, gzip;q=0.5", server);
        assertEquals(Optional.of("br"), r2.selectedEncoding());
        assertEquals(1.0, r2.quality());
    }

    @Test
    void respectsExplicitZeroQualityExclusionEvenWithWildcard() {
        List<String> server = List.of("br", "gzip", "deflate");

        EncodingNegotiationResult res = AcceptEncodingNegotiator.negotiate("br;q=0, *;q=0.5", server);
        assertTrue(res.acceptable());
        assertEquals(Optional.of("gzip"), res.selectedEncoding());
        assertEquals(EncodingNegotiationResult.MatchType.WILDCARD, res.matchType());
        assertEquals(0.5, res.quality());
    }

    @Test
    void returnsNotAcceptableWhenAllAndIdentityExcluded() {
        List<String> server = List.of("br", "gzip");

        EncodingNegotiationResult r1 = AcceptEncodingNegotiator.negotiate("br;q=0, gzip;q=0, identity;q=0", server);
        assertFalse(r1.acceptable());
        assertEquals(EncodingNegotiationResult.MatchType.NOT_ACCEPTABLE, r1.matchType());
        assertTrue(r1.selectedEncoding().isEmpty());
        assertTrue(r1.toContentEncodingHeader().isEmpty());

        EncodingNegotiationResult r2 = AcceptEncodingNegotiator.negotiate("deflate, *;q=0", server);
        assertFalse(r2.acceptable());
    }

    @Test
    void fallsBackToIdentityWhenNoCompressionMatchesAndIdentityNotExcluded() {
        List<String> server = List.of("br", "zstd");

        EncodingNegotiationResult res = AcceptEncodingNegotiator.negotiate("gzip, deflate", server);
        assertTrue(res.acceptable());
        assertEquals(Optional.of("identity"), res.selectedEncoding());
        assertEquals(EncodingNegotiationResult.MatchType.IDENTITY_DEFAULT, res.matchType());
        assertTrue(res.toContentEncodingHeader().isEmpty());
    }

    @Test
    void normalizesLegacyAliasesAndHandlesNullOrBlankHeaders() {
        // x-gzip normalized to gzip
        EncodingNegotiationResult aliasRes = AcceptEncodingNegotiator.negotiate("x-gzip;q=0.9, deflate;q=0.5", List.of("gzip", "deflate"));
        assertEquals(Optional.of("gzip"), aliasRes.selectedEncoding());
        assertEquals(0.9, aliasRes.quality());

        // Absent header (null) -> server's top preference
        EncodingNegotiationResult nullRes = AcceptEncodingNegotiator.negotiate(null, List.of("br", "gzip"));
        assertEquals(Optional.of("br"), nullRes.selectedEncoding());
        assertEquals(EncodingNegotiationResult.MatchType.WILDCARD, nullRes.matchType());

        // Blank header ("") -> identity only
        EncodingNegotiationResult blankRes = AcceptEncodingNegotiator.negotiate("   ", List.of("br", "gzip"));
        assertEquals(Optional.of("identity"), blankRes.selectedEncoding());
        assertEquals(EncodingNegotiationResult.MatchType.IDENTITY_DEFAULT, blankRes.matchType());
    }

    @Test
    void rejectsMalformedTokensAndInvalidQualityValues() {
        assertThrows(IllegalArgumentException.class, () -> AcceptEncodingNegotiator.parse("gzip;q=1.5"));
        assertThrows(IllegalArgumentException.class, () -> AcceptEncodingNegotiator.parse("gzip;q=-0.1"));
        assertThrows(IllegalArgumentException.class, () -> AcceptEncodingNegotiator.parse("gzip;q=0.1234"));
        assertThrows(IllegalArgumentException.class, () -> AcceptEncodingNegotiator.parse("bad coding;q=0.8"));
        assertThrows(IllegalArgumentException.class, () -> AcceptEncodingNegotiator.parse("gzip;q=0.5;q=0.9"));
    }
}
