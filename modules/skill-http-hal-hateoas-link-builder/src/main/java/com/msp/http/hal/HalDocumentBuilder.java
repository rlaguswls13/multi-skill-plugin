package com.msp.http.hal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * HAL (application/hal+json) HATEOAS document builder with _links and _embedded support (Pure Java 21).
 */
public final class HalDocumentBuilder {

    public record HalLink(String href, boolean templated, String title, String type) {
        public HalLink {
            Objects.requireNonNull(href, "href");
        }

        public static HalLink of(String href) {
            return new HalLink(href, false, null, null);
        }

        public static HalLink templated(String hrefTemplate, String title) {
            return new HalLink(hrefTemplate, true, title, null);
        }
    }

    private final Map<String, Object> properties = new LinkedHashMap<>();
    private final Map<String, List<HalLink>> links = new LinkedHashMap<>();
    private final Map<String, List<String>> embedded = new LinkedHashMap<>();

    private HalDocumentBuilder() {
    }

    public static HalDocumentBuilder create() {
        return new HalDocumentBuilder();
    }

    public HalDocumentBuilder property(String name, Object value) {
        properties.put(Objects.requireNonNull(name, "name"), value);
        return this;
    }

    public HalDocumentBuilder self(String href) {
        return link("self", HalLink.of(href));
    }

    public HalDocumentBuilder link(String rel, String href) {
        return link(rel, HalLink.of(href));
    }

    public HalDocumentBuilder link(String rel, HalLink link) {
        Objects.requireNonNull(rel, "rel");
        Objects.requireNonNull(link, "link");
        links.computeIfAbsent(rel, k -> new ArrayList<>()).add(link);
        return this;
    }

    public HalDocumentBuilder embed(String rel, HalDocumentBuilder child) {
        Objects.requireNonNull(rel, "rel");
        Objects.requireNonNull(child, "child");
        embedded.computeIfAbsent(rel, k -> new ArrayList<>()).add(child.toJson());
        return this;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : properties.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append(quote(e.getKey())).append(":").append(encodeValue(e.getValue()));
        }
        if (!links.isEmpty()) {
            if (!first) sb.append(",");
            first = false;
            sb.append("\"_links\":{");
            int li = 0;
            for (Map.Entry<String, List<HalLink>> e : links.entrySet()) {
                if (li++ > 0) sb.append(",");
                sb.append(quote(e.getKey())).append(":");
                List<HalLink> list = e.getValue();
                if (list.size() == 1) {
                    sb.append(encodeLink(list.get(0)));
                } else {
                    sb.append("[");
                    for (int i = 0; i < list.size(); i++) {
                        if (i > 0) sb.append(",");
                        sb.append(encodeLink(list.get(i)));
                    }
                    sb.append("]");
                }
            }
            sb.append("}");
        }
        if (!embedded.isEmpty()) {
            if (!first) sb.append(",");
            sb.append("\"_embedded\":{");
            int ei = 0;
            for (Map.Entry<String, List<String>> e : embedded.entrySet()) {
                if (ei++ > 0) sb.append(",");
                sb.append(quote(e.getKey())).append(":[");
                List<String> items = e.getValue();
                for (int i = 0; i < items.size(); i++) {
                    if (i > 0) sb.append(",");
                    sb.append(items.get(i));
                }
                sb.append("]");
            }
            sb.append("}");
        }
        return sb.append("}").toString();
    }

    private static String encodeLink(HalLink link) {
        StringBuilder sb = new StringBuilder("{\"href\":");
        sb.append(quote(link.href()));
        if (link.templated()) sb.append(",\"templated\":true");
        if (link.title() != null) sb.append(",\"title\":").append(quote(link.title()));
        if (link.type() != null) sb.append(",\"type\":").append(quote(link.type()));
        return sb.append("}").toString();
    }

    private static String encodeValue(Object v) {
        if (v == null) return "null";
        if (v instanceof Number || v instanceof Boolean) return v.toString();
        return quote(v.toString());
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
