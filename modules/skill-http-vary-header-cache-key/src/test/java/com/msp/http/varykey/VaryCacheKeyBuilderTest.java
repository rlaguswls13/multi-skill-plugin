package com.msp.http.varykey;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VaryCacheKeyBuilderTest {

    @Test
    void parsesAndCanonicalizesVaryHeaderOrderAndCasing() {
        VaryHeader v1 = VaryHeader.parse("Accept-Language, Accept-Encoding, accept-language");
        VaryHeader v2 = VaryHeader.parse("ACCEPT-ENCODING, Accept-Language");

        assertTrue(v1.isCacheable());
        assertEquals(List.of("accept-encoding", "accept-language"), v1.headerNames());
        assertEquals(v1, v2);
        assertEquals("accept-encoding, accept-language", v1.toHeaderValue());
    }

    @Test
    void detectsWildcardVaryAsUncacheable() {
        VaryHeader star = VaryHeader.parse("Accept-Encoding, *");
        assertTrue(star.wildcard());
        assertFalse(star.isCacheable());
        assertEquals("*", star.toHeaderValue());

        CacheKeyResult result = VaryCacheKeyBuilder.buildFromSingleValues(
                "GET", "/api/feed", "Accept-Encoding, *", Map.of("Accept-Encoding", "br")
        );
        assertFalse(result.cacheable());
        assertTrue(result.cacheKey().isEmpty());
        assertEquals("", result.sha256Hex());
    }

    @Test
    void producesIdenticalSha256KeyRegardlessOfHeaderCasingAndExtraWhitespace() {
        CacheKeyResult r1 = VaryCacheKeyBuilder.buildFromSingleValues(
                "get",
                "/v1/articles/42",
                "Accept-Encoding, Accept-Language",
                Map.of(
                        "Accept-Encoding", "br,   gzip",
                        "Accept-Language", "  ko-KR,  en;q=0.8 "
                )
        );
        CacheKeyResult r2 = VaryCacheKeyBuilder.buildFromSingleValues(
                "GET",
                "/v1/articles/42",
                "accept-language, accept-encoding",
                Map.of(
                        "accept-language", "ko-KR, en;q=0.8",
                        "ACCEPT-ENCODING", "br, gzip",
                        "User-Agent", "ignored-because-not-in-vary"
                )
        );

        assertTrue(r1.cacheable());
        assertEquals(64, r1.sha256Hex().length());
        assertEquals(r1.canonicalInput(), r2.canonicalInput());
        assertEquals(r1.sha256Hex(), r2.sha256Hex());
    }

    @Test
    void distinguishesAbsentHeaderFromEmptyHeaderAndDifferentValues() {
        VaryHeader vary = VaryHeader.parse("Accept-Encoding");

        CacheKeyResult absent = VaryCacheKeyBuilder.build("GET", "/item", vary, Map.of());
        CacheKeyResult empty = VaryCacheKeyBuilder.build("GET", "/item", vary, Map.of("Accept-Encoding", List.of("")));
        CacheKeyResult gzip = VaryCacheKeyBuilder.build("GET", "/item", vary, Map.of("Accept-Encoding", List.of("gzip")));

        assertNotEquals(absent.sha256Hex(), empty.sha256Hex());
        assertNotEquals(empty.sha256Hex(), gzip.sha256Hex());
        assertTrue(absent.canonicalInput().contains("accept-encoding=<absent>"));
    }

    @Test
    void mergesMultipleVaryHeaderLinesAndMultiValuedRequestHeaders() {
        VaryHeader merged = VaryHeader.parseAll(List.of("Accept-Encoding", "Origin, Accept-Language"));
        assertEquals(List.of("accept-encoding", "accept-language", "origin"), merged.headerNames());

        CacheKeyResult multiLine = VaryCacheKeyBuilder.build(
                "GET",
                "/data",
                merged,
                Map.of("Accept-Encoding", List.of("br", "gzip"))
        );
        CacheKeyResult singleCombined = VaryCacheKeyBuilder.build(
                "GET",
                "/data",
                merged,
                Map.of("accept-encoding", List.of("br, gzip"))
        );

        assertEquals(multiLine.sha256Hex(), singleCombined.sha256Hex());
    }

    @Test
    void rejectsInvalidVaryHeaderTokensAndBlankMethodOrUri() {
        assertThrows(IllegalArgumentException.class, () -> VaryHeader.parse("Bad Header Name"));
        assertThrows(IllegalArgumentException.class, () -> VaryCacheKeyBuilder.buildFromSingleValues("", "/a", "Origin", Map.of()));
        assertThrows(IllegalArgumentException.class, () -> VaryCacheKeyBuilder.buildFromSingleValues("GET", "   ", "Origin", Map.of()));
    }
}
