package com.msp.http.robots;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.*;

class RobotsTxtRuleMatcherTest {

    private static final String SAMPLE = """
            User-agent: *
            Disallow: /admin/
            Allow: /admin/public/
            Disallow: /*.pdf$
            Crawl-delay: 2.5

            User-agent: Googlebot
            Disallow: /private/

            Sitemap: https://example.com/sitemap.xml
            """;

    @Test
    void longestMatchAndAllowTieBreakingWorkCorrectly() {
        RobotsTxtRuleMatcher matcher = RobotsTxtRuleMatcher.parse(SAMPLE);
        assertFalse(matcher.isAllowed("MyCrawler/1.0", "/admin/dashboard"));
        assertTrue(matcher.isAllowed("MyCrawler/1.0", "/admin/public/info.html"));
        assertFalse(matcher.isAllowed("MyCrawler/1.0", "/docs/spec.pdf"));
        assertTrue(matcher.isAllowed("MyCrawler/1.0", "/docs/spec.pdf?dl=1"));
    }

    @Test
    void selectsSpecificUserAgentGroupOverWildcard() {
        RobotsTxtRuleMatcher matcher = RobotsTxtRuleMatcher.parse(SAMPLE);
        assertTrue(matcher.isAllowed("Googlebot/2.1", "/admin/dashboard"));
        assertFalse(matcher.isAllowed("Googlebot/2.1", "/private/data"));
    }

    @Test
    void extractsCrawlDelayAndSitemaps() {
        RobotsTxtRuleMatcher matcher = RobotsTxtRuleMatcher.parse(SAMPLE);
        assertEquals(OptionalDouble.of(2.5), matcher.crawlDelaySeconds("MyCrawler"));
        assertEquals(OptionalDouble.empty(), matcher.crawlDelaySeconds("Googlebot"));
        assertEquals(List.of("https://example.com/sitemap.xml"), matcher.sitemaps());
    }
}
