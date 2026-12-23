package com.msp.cloud.banner;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class StartupBannerRendererTest {

    @Test
    void rendersFramedBannerWithMetadata() {
        String banner = StartupBannerRenderer.render("msp-api", "4.0.0", "prod", "21.0.5");
        assertTrue(banner.contains("msp-api v4.0.0"));
        assertTrue(banner.contains("profile=prod"));
        assertTrue(banner.contains("java=21.0.5"));
        assertTrue(banner.startsWith("+"));
    }

    @Test
    void defaultsBlankProfileToDefault() {
        String banner = StartupBannerRenderer.render("svc", "1.0.0", "", "21");
        assertTrue(banner.contains("profile=default"));
    }

    @Test
    void alignsBordersConsistently() {
        String[] lines = StartupBannerRenderer.render("app", "1.0", "dev", "21").split("\n");
        int w = lines[0].length();
        for (String line : lines) {
            assertTrue(line.length() == w);
        }
    }
}
