package com.msp.dsl.cssbuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Fluent programmatic CSS stylesheet builder with Grid/Flexbox helpers and {@code @media} blocks.
 */
public final class CssStyleSheetBuilder {

    public static final class RuleBuilder {
        private final String selector;
        private final Map<String, String> declarations = new LinkedHashMap<>();

        private RuleBuilder(String selector) {
            this.selector = requireNonBlank(selector, "selector");
        }

        public RuleBuilder prop(String property, String value) {
            String p = requireNonBlank(property, "property");
            String v = requireNonBlank(value, "value");
            if (p.contains("{") || p.contains("}") || v.contains("{") || v.contains("}")) {
                throw new IllegalArgumentException("Braces are not allowed in CSS property or value");
            }
            declarations.put(p, v);
            return this;
        }

        public RuleBuilder flex(String direction, String justifyContent, String alignItems, String gap) {
            prop("display", "flex");
            if (direction != null) prop("flex-direction", direction);
            if (justifyContent != null) prop("justify-content", justifyContent);
            if (alignItems != null) prop("align-items", alignItems);
            if (gap != null) prop("gap", gap);
            return this;
        }

        public RuleBuilder grid(String templateColumns, String gap) {
            prop("display", "grid");
            prop("grid-template-columns", templateColumns);
            if (gap != null) prop("gap", gap);
            return this;
        }

        String render(String indent) {
            StringBuilder sb = new StringBuilder();
            sb.append(indent).append(selector).append(" {\n");
            for (var entry : declarations.entrySet()) {
                sb.append(indent).append("  ").append(entry.getKey()).append(": ").append(entry.getValue()).append(";\n");
            }
            sb.append(indent).append("}");
            return sb.toString();
        }
    }

    private final List<String> blocks = new ArrayList<>();

    public CssStyleSheetBuilder rule(String selector, Consumer<RuleBuilder> spec) {
        Objects.requireNonNull(spec, "spec must not be null");
        RuleBuilder rb = new RuleBuilder(selector);
        spec.accept(rb);
        blocks.add(rb.render(""));
        return this;
    }

    public CssStyleSheetBuilder media(String query, Consumer<CssStyleSheetBuilder> nestedSpec) {
        String q = requireNonBlank(query, "query");
        Objects.requireNonNull(nestedSpec, "nestedSpec must not be null");
        CssStyleSheetBuilder inner = new CssStyleSheetBuilder();
        nestedSpec.accept(inner);
        StringBuilder sb = new StringBuilder();
        sb.append("@media ").append(q).append(" {\n");
        for (String block : inner.blocks) {
            for (String line : block.split("\n")) {
                sb.append("  ").append(line).append("\n");
            }
        }
        sb.append("}");
        blocks.add(sb.toString());
        return this;
    }

    public String build() {
        return String.join("\n\n", blocks);
    }

    private static String requireNonBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }
}
