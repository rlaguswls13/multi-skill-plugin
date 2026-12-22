package com.msp.dsl.htmldsl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * XSS-safe fluent HTML DOM builder that automatically HTML-escapes all text nodes and attribute
 * values and properly handles HTML5 void elements ({@code img}, {@code br}, {@code input}, etc.).
 */
public final class HtmlTagDslBuilder {

    private static final Set<String> VOID_TAGS = Set.of(
            "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "source", "track", "wbr");

    private final String tag;
    private final Map<String, String> attributes = new LinkedHashMap<>();
    private final List<String> children = new ArrayList<>();

    private HtmlTagDslBuilder(String tag) {
        Objects.requireNonNull(tag, "tag cannot be null");
        if (!tag.matches("[A-Za-z][A-Za-z0-9-]*")) {
            throw new IllegalArgumentException("Invalid HTML tag name: " + tag);
        }
        this.tag = tag.toLowerCase(Locale.ROOT);
    }

    public static HtmlTagDslBuilder el(String tag) {
        return new HtmlTagDslBuilder(tag);
    }

    public HtmlTagDslBuilder attr(String name, String value) {
        Objects.requireNonNull(name, "attr name cannot be null");
        if (!name.matches("[A-Za-z_:][A-Za-z0-9_.:-]*")) {
            throw new IllegalArgumentException("Invalid HTML attribute name: " + name);
        }
        attributes.put(name, value == null ? "" : value);
        return this;
    }

    public HtmlTagDslBuilder text(String content) {
        if (content != null) {
            children.add(escapeHtml(content));
        }
        return this;
    }

    public HtmlTagDslBuilder child(String childTag, Consumer<HtmlTagDslBuilder> spec) {
        HtmlTagDslBuilder child = new HtmlTagDslBuilder(childTag);
        if (spec != null) spec.accept(child);
        children.add(child.render());
        return this;
    }

    public String render() {
        StringBuilder sb = new StringBuilder();
        sb.append('<').append(tag);
        for (var e : attributes.entrySet()) {
            sb.append(' ').append(e.getKey()).append("=\"").append(escapeHtml(e.getValue())).append('"');
        }
        sb.append('>');
        if (!VOID_TAGS.contains(tag)) {
            for (String c : children) {
                sb.append(c);
            }
            sb.append("</").append(tag).append('>');
        }
        return sb.toString();
    }

    public static String escapeHtml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
