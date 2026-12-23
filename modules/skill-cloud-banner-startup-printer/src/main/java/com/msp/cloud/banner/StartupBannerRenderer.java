package com.msp.cloud.banner;

import java.util.Objects;

/**
 * Pure Java 21 framed ASCII startup banner renderer.
 */
public final class StartupBannerRenderer {

    private StartupBannerRenderer() {
    }

    public static String render(String appName, String version, String profile, String javaVersion) {
        Objects.requireNonNull(appName, "appName must not be null");
        Objects.requireNonNull(version, "version must not be null");
        String p = (profile == null || profile.isBlank()) ? "default" : profile;
        String j = (javaVersion == null || javaVersion.isBlank()) ? System.getProperty("java.version", "21") : javaVersion;
        String l1 = "  " + appName + " v" + version;
        String l2 = "  profile=" + p + " | java=" + j;
        int width = Math.max(l1.length(), l2.length()) + 2;
        String border = "+" + "-".repeat(width) + "+";
        return border + "\n"
                + "|" + pad(l1, width) + "|\n"
                + "|" + pad(l2, width) + "|\n"
                + border + "\n";
    }

    private static String pad(String s, int width) {
        return s + " ".repeat(Math.max(0, width - s.length()));
    }
}
