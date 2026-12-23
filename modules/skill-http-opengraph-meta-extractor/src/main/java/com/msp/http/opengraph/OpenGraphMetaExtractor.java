package com.msp.http.opengraph;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts OpenGraph (og:*), Twitter Card (twitter:*), HTML title, and canonical link metadata.
 */
public final class OpenGraphMetaExtractor {

    private static final Pattern META_TAG = Pattern.compile("<meta\\s+([^>]*?)/?>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern LINK_TAG = Pattern.compile("<link\\s+([^>]*?)/?>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TITLE_TAG = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern ATTR = Pattern.compile("([a-zA-Z0-9_:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+))");

    public record PageMetadata(
            Optional<String> htmlTitle,
            Optional<String> canonicalUrl,
            Map<String, String> openGraph,
            Map<String, String> twitterCard
    ) {
        public Optional<String> resolvedTitle() {
            return Optional.ofNullable(openGraph.get("og:title"))
                    .or(() -> Optional.ofNullable(twitterCard.get("twitter:title")))
                    .or(() -> htmlTitle);
        }
    }

    private OpenGraphMetaExtractor() {
    }

    public static PageMetadata extract(String html) {
        if (html == null || html.isBlank()) {
            return new PageMetadata(Optional.empty(), Optional.empty(), Map.of(), Map.of());
        }
        Optional<String> title = Optional.empty();
        Matcher tm = TITLE_TAG.matcher(html);
        if (tm.find()) {
            String t = decodeEntities(tm.group(1).trim());
            if (!t.isEmpty()) title = Optional.of(t);
        }

        Optional<String> canonical = Optional.empty();
        Matcher lm = LINK_TAG.matcher(html);
        while (lm.find()) {
            Map<String, String> attrs = parseAttrs(lm.group(1));
            if ("canonical".equalsIgnoreCase(attrs.get("rel")) && attrs.containsKey("href")) {
                canonical = Optional.of(decodeEntities(attrs.get("href")));
                break;
            }
        }

        Map<String, String> og = new LinkedHashMap<>();
        Map<String, String> tw = new LinkedHashMap<>();
        Matcher mm = META_TAG.matcher(html);
        while (mm.find()) {
            Map<String, String> attrs = parseAttrs(mm.group(1));
            String content = attrs.get("content");
            if (content == null) continue;
            String key = attrs.getOrDefault("property", attrs.get("name"));
            if (key == null) continue;
            String lowerKey = key.toLowerCase(Locale.ROOT);
            if (lowerKey.startsWith("og:")) {
                og.putIfAbsent(lowerKey, decodeEntities(content));
            } else if (lowerKey.startsWith("twitter:")) {
                tw.putIfAbsent(lowerKey, decodeEntities(content));
            }
        }
        return new PageMetadata(title, canonical, Collections.unmodifiableMap(og), Collections.unmodifiableMap(tw));
    }

    private static Map<String, String> parseAttrs(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        Matcher am = ATTR.matcher(raw);
        while (am.find()) {
            String name = am.group(1).toLowerCase(Locale.ROOT);
            String val = am.group(2) != null ? am.group(2) : (am.group(3) != null ? am.group(3) : am.group(4));
            map.put(name, val);
        }
        return map;
    }

    private static String decodeEntities(String s) {
        return s.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
    }
}
