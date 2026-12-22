package com.msp.http.earlyhints;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EarlyHintsLinkBuilderTest {

    @Test
    void buildsPreloadPreconnectAndFontHints() {
        EarlyHintsLinkBuilder builder = new EarlyHintsLinkBuilder()
                .preload("/assets/app.css", "style")
                .preconnect("https://cdn.example.com", true)
                .preloadFont("/fonts/inter.woff2");

        var lines = builder.buildHeaderLines();
        assertEquals(3, lines.size());
        assertEquals("</assets/app.css>; rel=preload; as=style", lines.get(0));
        assertEquals("<https://cdn.example.com>; rel=preconnect; crossorigin", lines.get(1));
        assertEquals("</fonts/inter.woff2>; rel=preload; as=font; crossorigin=anonymous; fetchpriority=high", lines.get(2));
    }

    @Test
    void buildsHttp103BlockAndCombinedHeader() {
        EarlyHintsLinkBuilder builder = new EarlyHintsLinkBuilder()
                .modulePreload("/js/main.mjs");

        String block = builder.buildHttp103ResponseBlock();
        assertTrue(block.startsWith("HTTP/1.1 103 Early Hints\r\n"));
        assertTrue(block.contains("Link: </js/main.mjs>; rel=modulepreload; as=script\r\n"));
        assertTrue(block.endsWith("\r\n\r\n"));
        assertEquals("</js/main.mjs>; rel=modulepreload; as=script", builder.buildCombinedHeader());
    }

    @Test
    void rejectsMalformedUriWithAngleBrackets() {
        assertThrows(IllegalArgumentException.class,
                () -> new EarlyHintsLinkBuilder().preload("</bad>", "style"));
    }
}
