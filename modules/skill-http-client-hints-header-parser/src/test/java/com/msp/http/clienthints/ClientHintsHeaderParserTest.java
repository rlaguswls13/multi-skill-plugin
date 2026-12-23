package com.msp.http.clienthints;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ClientHintsHeaderParserTest {

    @Test
    void parsesBrandVersionPairs() {
        var brands = ClientHintsHeaderParser.parseBrands(
                "\"Chromium\";v=\"122\", \"Not(A:Brand\";v=\"24\", \"Google Chrome\";v=\"122\"");
        assertEquals(3, brands.size());
        assertEquals("Google Chrome", brands.get(2).brand());
        assertEquals("122", brands.get(2).version());
    }

    @Test
    void parsesCombinedClientHintHeadersCaseInsensitively() {
        var hints = ClientHintsHeaderParser.parseHeaders(Map.of(
                "sec-ch-ua", "\"Chromium\";v=\"122\"",
                "sec-ch-ua-mobile", "?1",
                "sec-ch-ua-platform", "\"Android\""
        ));
        assertTrue(hints.mobile());
        assertEquals("Android", hints.platform());
        assertTrue(hints.hasBrand("Chromium"));
    }

    @Test
    void handlesMissingHeadersGracefully() {
        var hints = ClientHintsHeaderParser.parseHeaders(Map.of());
        assertTrue(hints.brands().isEmpty());
        assertFalse(hints.mobile());
        assertEquals("", hints.platform());
    }
}
