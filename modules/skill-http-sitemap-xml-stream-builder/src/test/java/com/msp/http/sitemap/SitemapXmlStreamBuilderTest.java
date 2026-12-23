package com.msp.http.sitemap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SitemapXmlStreamBuilderTest {

    @Test
    void buildsEscapedUrlSetXml() {
        String xml = SitemapXmlStreamBuilder.buildUrlSet(List.of(
                new SitemapXmlStreamBuilder.UrlEntry("https://example.com/search?a=1&b=2", "2026-12-23", "daily", 0.8)
        ));
        assertTrue(xml.contains("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">"));
        assertTrue(xml.contains("<loc>https://example.com/search?a=1&amp;b=2</loc>"));
        assertTrue(xml.contains("<priority>0.8</priority>"));
    }

    @Test
    void buildsSitemapIndexXml() {
        String xml = SitemapXmlStreamBuilder.buildSitemapIndex(List.of(
                new SitemapXmlStreamBuilder.SitemapRef("https://example.com/sitemap-1.xml", "2026-12-01")
        ));
        assertTrue(xml.contains("<sitemapindex xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">"));
        assertTrue(xml.contains("<loc>https://example.com/sitemap-1.xml</loc>"));
    }

    @Test
    void rejectsOutOfRangePriority() {
        assertThrows(IllegalArgumentException.class,
                () -> new SitemapXmlStreamBuilder.UrlEntry("https://example.com", null, null, 1.5));
    }
}
