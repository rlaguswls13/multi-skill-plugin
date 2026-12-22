package com.msp.dsl.gqlbuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Fluent GraphQL {@code query} / {@code mutation} DSL builder supporting named operations,
 * typed variables, field arguments, aliases, and arbitrarily nested selection sets.
 */
public final class GraphQlQueryBuilderDsl {

    public static final class FieldBuilder {
        private final String alias;
        private final String name;
        private final Map<String, Object> args = new LinkedHashMap<>();
        private final List<FieldBuilder> children = new ArrayList<>();

        FieldBuilder(String alias, String name) {
            this.alias = alias;
            this.name = Objects.requireNonNull(name, "field name cannot be null");
        }

        public FieldBuilder arg(String key, Object value) {
            args.put(Objects.requireNonNull(key, "arg key cannot be null"), value);
            return this;
        }

        public FieldBuilder field(String childName) {
            children.add(new FieldBuilder(null, childName));
            return this;
        }

        public FieldBuilder field(String childName, Consumer<FieldBuilder> nested) {
            FieldBuilder child = new FieldBuilder(null, childName);
            nested.accept(child);
            children.add(child);
            return this;
        }

        public FieldBuilder aliasField(String childAlias, String childName, Consumer<FieldBuilder> nested) {
            FieldBuilder child = new FieldBuilder(childAlias, childName);
            if (nested != null) nested.accept(child);
            children.add(child);
            return this;
        }

        String render(int indent) {
            String pad = "  ".repeat(indent);
            StringBuilder sb = new StringBuilder(pad);
            if (alias != null && !alias.isBlank()) {
                sb.append(alias).append(": ");
            }
            sb.append(name);
            if (!args.isEmpty()) {
                sb.append('(');
                sb.append(args.entrySet().stream()
                        .map(e -> e.getKey() + ": " + formatValue(e.getValue()))
                        .collect(Collectors.joining(", ")));
                sb.append(')');
            }
            if (!children.isEmpty()) {
                sb.append(" {\n");
                for (FieldBuilder c : children) {
                    sb.append(c.render(indent + 1)).append('\n');
                }
                sb.append(pad).append('}');
            }
            return sb.toString();
        }
    }

    private final String operationType;
    private final String operationName;
    private final Map<String, String> variables = new LinkedHashMap<>();
    private final List<FieldBuilder> rootFields = new ArrayList<>();

    private GraphQlQueryBuilderDsl(String operationType, String operationName) {
        this.operationType = operationType;
        this.operationName = operationName;
    }

    public static GraphQlQueryBuilderDsl query(String operationName) {
        return new GraphQlQueryBuilderDsl("query", operationName);
    }

    public static GraphQlQueryBuilderDsl mutation(String operationName) {
        return new GraphQlQueryBuilderDsl("mutation", operationName);
    }

    public GraphQlQueryBuilderDsl variable(String varName, String gqlType) {
        String key = varName.startsWith("$") ? varName : "$" + varName;
        variables.put(key, Objects.requireNonNull(gqlType, "gqlType cannot be null"));
        return this;
    }

    public GraphQlQueryBuilderDsl field(String name, Consumer<FieldBuilder> spec) {
        FieldBuilder fb = new FieldBuilder(null, name);
        spec.accept(fb);
        rootFields.add(fb);
        return this;
    }

    public String build() {
        StringBuilder sb = new StringBuilder(operationType);
        if (operationName != null && !operationName.isBlank()) {
            sb.append(' ').append(operationName);
        }
        if (!variables.isEmpty()) {
            sb.append('(');
            sb.append(variables.entrySet().stream()
                    .map(e -> e.getKey() + ": " + e.getValue())
                    .collect(Collectors.joining(", ")));
            sb.append(')');
        }
        sb.append(" {\n");
        for (FieldBuilder f : rootFields) {
            sb.append(f.render(1)).append('\n');
        }
        sb.append('}');
        return sb.toString();
    }

    private static String formatValue(Object v) {
        if (v == null) return "null";
        if (v instanceof String s) {
            if (s.startsWith("$")) return s;
            return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
        return v.toString();
    }
}
