package com.msp.dsl.xmldsl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Fluent XML builder supporting XML declaration, namespaces ({@code xmlns}), attributes,
 * escaped text nodes, self-closing tags, and {@code <![CDATA[...]]>} sections.
 */
public final class XmlFluentStreamBuilder {

    private final String name;
    private final Map<String, String> attrs = new LinkedHashMap<>();
    private final List<String> children = new ArrayList<>();

    private XmlFluentStreamBuilder(String name) {
        Objects.requireNonNull(name, "element name cannot be null");
        if (!name.matches("[A-Za-z_][A-Za-z0-9_.:-]*")) {
            throw new IllegalArgumentException("Invalid XML element name: " + name);
        }
        this.name = name;
    }

    public static XmlFluentStreamBuilder element(String name) {
        return new XmlFluentStreamBuilder(name);
    }

    public XmlFluentStreamBuilder namespace(String prefix, String uri) {
        String attrName = (prefix == null || prefix.isBlank()) ? "xmlns" : "xmlns:" + prefix;
        attrs.put(attrName, Objects.requireNonNull(uri, "uri cannot be null"));
        return this;
    }

    public XmlFluentStreamBuilder attr(String key, String value) {
        attrs.put(Objects.requireNonNull(key, "key cannot be null"), value == null ? "" : value);
        return this;
    }

    public XmlFluentStreamBuilder text(String content) {
        if (content != null) {
            children.add(escapeXml(content));
        }
        return this;
    }

    public XmlFluentStreamBuilder cdata(String raw) {
        if (raw != null) {
            String safe = raw.replace("]]>", "]]]]><![CDATA[>");
            children.add("<![CDATA[" + safe + "]]>");
        }
        return this;
    }

    public XmlFluentStreamBuilder child(String childName, Consumer<XmlFluentStreamBuilder> spec) {
        XmlFluentStreamBuilder c = new XmlFluentStreamBuilder(childName);
        if (spec != null) spec.accept(c);
        children.add(c.render());
        return this;
    }

    public String render() {
        StringBuilder sb = new StringBuilder();
        sb.append('<').append(name);
        for (var e : attrs.entrySet()) {
            sb.append(' ').append(e.getKey()).append("=\"").append(escapeXml(e.getValue())).append('"');
        }
        if (children.isEmpty()) {
            sb.append("/>");
        } else {
            sb.append('>');
            for (String c : children) sb.append(c);
            sb.append("</").append(name).append('>');
        }
        return sb.toString();
    }

    public String renderDocument() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" + render();
    }

    public static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
