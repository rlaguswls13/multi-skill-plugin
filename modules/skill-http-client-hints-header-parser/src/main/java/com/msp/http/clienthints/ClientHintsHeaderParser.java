package com.msp.http.clienthints;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 Sec-CH-UA User-Agent Client Hints structured header parser.
 */
public final class ClientHintsHeaderParser {

    private static final Pattern BRAND_VERSION = Pattern.compile("\"([^\"]+)\"\\s*;\\s*v\\s*=\\s*\"([^\"]+)\"");

    public record BrandVersion(String brand, String version) {
    }

    public record ClientHints(List<BrandVersion> brands, boolean mobile, String platform) {
        public boolean hasBrand(String brandSubstring) {
            return brands.stream().anyMatch(b -> b.brand().contains(brandSubstring));
        }
    }

    private ClientHintsHeaderParser() {
    }

    public static List<BrandVersion> parseBrands(String secChUa) {
        if (secChUa == null || secChUa.isBlank()) {
            return List.of();
        }
        List<BrandVersion> list = new ArrayList<>();
        Matcher m = BRAND_VERSION.matcher(secChUa);
        while (m.find()) {
            list.add(new BrandVersion(m.group(1), m.group(2)));
        }
        return List.copyOf(list);
    }

    public static ClientHints parseHeaders(Map<String, String> headers) {
        String ua = findIgnoreCase(headers, "Sec-CH-UA");
        String mob = findIgnoreCase(headers, "Sec-CH-UA-Mobile");
        String plat = findIgnoreCase(headers, "Sec-CH-UA-Platform");
        boolean isMobile = "?1".equals(mob == null ? "" : mob.trim());
        String cleanPlatform = plat == null ? "" : plat.trim().replaceAll("^\"|\"$", "");
        return new ClientHints(parseBrands(ua), isMobile, cleanPlatform);
    }

    private static String findIgnoreCase(Map<String, String> headers, String key) {
        if (headers == null) return null;
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }
}
