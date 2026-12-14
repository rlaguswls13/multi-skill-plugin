package com.msp.val.xss;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sanitizes untrusted HTML fragments by stripping {@code <script>}/{@code <style>} blocks,
 * removing non-allowlisted tags, and permitting only safe attributes (blocking {@code on*} handlers
 * and {@code javascript:}/{@code data:} URLs).
 */
public final class HtmlWhitelistSanitizer {

    private static final Pattern BLOCK_STRIP = Pattern.compile("(?is)<(script|style|iframe|object|embed)[^>]*>.*?</\\1>");
    private static final Pattern TAG_PATTERN = Pattern.compile("<(/?)([a-zA-Z0-9]+)([^>]*)>");
    private static final Pattern ATTR_PATTERN = Pattern.compile("([a-zA-Z0-9_-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+))");

    private final Set<String> allowedTags;
    private final Set<String> allowedAttributes;

    public HtmlWhitelistSanitizer(Set<String> allowedTags, Set<String> allowedAttributes) {
        this.allowedTags = Set.copyOf(Objects.requireNonNull(allowedTags, "allowedTags"));
        this.allowedAttributes = Set.copyOf(Objects.requireNonNull(allowedAttributes, "allowedAttributes"));
    }

    public static HtmlWhitelistSanitizer basicFormatting() {
        return new HtmlWhitelistSanitizer(
                Set.of("b", "i", "em", "strong", "u", "p", "br", "ul", "ol", "li", "a", "code", "pre"),
                Set.of("href", "title")
        );
    }

    public String sanitize(String html) {
        Objects.requireNonNull(html, "html");
        String cleaned = BLOCK_STRIP.matcher(html).replaceAll("");
        Matcher m = TAG_PATTERN.matcher(cleaned);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            boolean closing = !m.group(1).isEmpty();
            String tag = m.group(2).toLowerCase(Locale.ROOT);
            String rawAttrs = m.group(3);
            if (!allowedTags.contains(tag)) {
                m.appendReplacement(out, "");
                continue;
            }
            if (closing) {
                m.appendReplacement(out, "</" + tag + ">");
            } else {
                String safeAttrs = sanitizeAttributes(rawAttrs);
                boolean selfClose = rawAttrs.trim().endsWith("/");
                String replacement = "<" + tag + safeAttrs + (selfClose ? "/>" : ">");
                m.appendReplacement(out, Matcher.quoteReplacement(replacement));
            }
        }
        m.appendTail(out);
        return out.toString();
    }

    private String sanitizeAttributes(String rawAttrs) {
        StringBuilder sb = new StringBuilder();
        Matcher am = ATTR_PATTERN.matcher(rawAttrs);
        while (am.find()) {
            String name = am.group(1).toLowerCase(Locale.ROOT);
            String val = am.group(2) != null ? am.group(2) : (am.group(3) != null ? am.group(3) : am.group(4));
            if (name.startsWith("on") || !allowedAttributes.contains(name)) continue;
            if (name.equals("href") && !isSafeUrl(val)) continue;
            sb.append(' ').append(name).append("=\"").append(escapeAttr(val)).append('"');
        }
        return sb.toString();
    }

    private static boolean isSafeUrl(String url) {
        String lower = url.trim().toLowerCase(Locale.ROOT);
        return lower.startsWith("https://") || lower.startsWith("http://")
                || lower.startsWith("mailto:") || lower.startsWith("/") || lower.startsWith("#");
    }

    private static String escapeAttr(String s) {
        return s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
