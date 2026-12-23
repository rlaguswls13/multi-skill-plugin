package com.msp.test.mojibake;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class EncodingMojibakeProberTest {

    @Test
    void passesCleanUtf8RoundTrip() {
        var report = EncodingMojibakeProber.verifyRoundTrip(
                s -> new String(s.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8));
        assertTrue(report.allPassed());
        assertTrue(report.testedCount() >= 5);
    }

    @Test
    void detectsLatin1MojibakeCorruption() {
        var report = EncodingMojibakeProber.verifyRoundTrip(
                s -> new String(s.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1));
        assertFalse(report.allPassed());
        assertFalse(report.failedSamples().isEmpty());
    }

    @Test
    void identifiesReplacementCharAndCommonMojibake() {
        assertTrue(EncodingMojibakeProber.looksCorrupted("broken \uFFFD text"));
        assertFalse(EncodingMojibakeProber.looksCorrupted("정상 한글 텍스트"));
    }
}
