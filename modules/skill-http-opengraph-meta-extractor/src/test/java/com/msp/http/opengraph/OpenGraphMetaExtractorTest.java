package com.msp.http.opengraph;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class OpenGraphMetaExtractorTest {

    @Test
    void extractsOpenGraphTwitterTitleAndCanonical() {
        String html = """
                <html><head>
                  <title>Fallback Title</title>
                  <link rel="canonical" href="https://example.com/posts/1" />
                  <meta property="og:title" content="OG &amp; Title" />
                  <meta property="og:image" content="https://example.com/img.png" />
                  <meta name="twitter:card" content="summary_large_image" />
                </head></html>
                """;
        var meta = OpenGraphMetaExtractor.extract(html);
        assertEquals(Optional.of("Fallback Title"), meta.htmlTitle());
        assertEquals(Optional.of("https://example.com/posts/1"), meta.canonicalUrl());
        assertEquals("OG & Title", meta.openGraph().get("og:title"));
        assertEquals("summary_large_image", meta.twitterCard().get("twitter:card"));
        assertEquals(Optional.of("OG & Title"), meta.resolvedTitle());
    }

    @Test
    void fallsBackToHtmlTitleWhenOgAbsent() {
        var meta = OpenGraphMetaExtractor.extract("<head><title>Plain Page</title></head>");
        assertEquals(Optional.of("Plain Page"), meta.resolvedTitle());
        assertTrue(meta.openGraph().isEmpty());
    }

    @Test
    void handlesEmptyInput() {
        var meta = OpenGraphMetaExtractor.extract("");
        assertTrue(meta.resolvedTitle().isEmpty());
        assertTrue(meta.canonicalUrl().isEmpty());
    }
}
