package com.msp.text.htmlexcerpt;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Extracts readable plain text from HTML (removing {@code <script>}/{@code <style>} blocks and tags)
 * and builds a bounded search snippet highlighting matching query terms with {@code <mark>...</mark>}.
 */
public final class HtmlTextExcerptGenerator {

    private static final Pattern SCRIPT_STYLE = Pattern.compile("(?is)<(script|style)\\b[^>]*>.*?</\\1>");
    private static final Pattern TAGS = Pattern.compile("<[^>]+>");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private HtmlTextExcerptGenerator() {}

    public static String extractPlainText(String html) {
        Objects.requireNonNull(html, "html cannot be null");
        String cleaned = SCRIPT_STYLE.matcher(html).replaceAll(" ");
        cleaned = TAGS.matcher(cleaned).replaceAll(" ");
        cleaned = cleaned.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ");
        return WHITESPACE.matcher(cleaned).replaceAll(" ").trim();
    }

    public static String generateExcerpt(String html, String query, int maxLength) {
        if (maxLength <= 0) {
            throw new IllegalArgumentException("maxLength must be positive");
        }
        String text = extractPlainText(html);
        if (text.isEmpty()) {
            return "";
        }
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
        }
        int matchIdx = text.toLowerCase(Locale.ROOT).indexOf(q.toLowerCase(Locale.ROOT));
        int start = 0;
        if (matchIdx >= 0) {
            start = Math.max(0, matchIdx - (maxLength - q.length()) / 2);
        }
        int end = Math.min(text.length(), start + maxLength);
        String window = text.substring(start, end);
        String highlighted = Pattern.compile(Pattern.quote(q), Pattern.CASE_INSENSITIVE)
                .matcher(window)
                .replaceAll(mr -> "<mark>" + mr.group() + "</mark>");
        return (start > 0 ? "..." : "") + highlighted + (end < text.length() ? "..." : "");
    }
}
