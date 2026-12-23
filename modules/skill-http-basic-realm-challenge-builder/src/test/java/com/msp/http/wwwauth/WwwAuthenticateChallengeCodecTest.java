package com.msp.http.wwwauth;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WwwAuthenticateChallengeCodecTest {

    @Test
    void buildsBasicRealmChallengeWithUtf8() {
        String hdr = WwwAuthenticateChallengeCodec.Challenge.basic("Admin Area", true).format();
        assertEquals("Basic realm=\"Admin Area\", charset=\"UTF-8\"", hdr);
    }

    @Test
    void buildsAndParsesBearerErrorChallenge() {
        String hdr = WwwAuthenticateChallengeCodec.buildHeader(List.of(
                WwwAuthenticateChallengeCodec.Challenge.bearer("api", "invalid_token", "Token expired")));
        var parsed = WwwAuthenticateChallengeCodec.parseHeader(hdr);
        assertEquals(1, parsed.size());
        assertEquals("Bearer", parsed.get(0).scheme());
        assertEquals("invalid_token", parsed.get(0).parameters().get("error"));
    }

    @Test
    void parsesBasicAndBearerCombinedHeader() {
        String hdr = "Basic realm=\"Web\", Bearer realm=\"API\"";
        var parsed = WwwAuthenticateChallengeCodec.parseHeader(hdr);
        assertEquals(2, parsed.size());
        assertEquals("Basic", parsed.get(0).scheme());
        assertEquals("Bearer", parsed.get(1).scheme());
    }
}
