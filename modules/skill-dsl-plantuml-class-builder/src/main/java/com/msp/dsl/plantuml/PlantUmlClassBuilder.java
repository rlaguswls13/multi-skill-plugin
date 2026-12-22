package com.msp.dsl.plantuml;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Fluent PlantUML class diagram builder emitting {@code @startuml ... @enduml} scripts
 * for classes, interfaces, enums, members, and UML relationships.
 */
public final class PlantUmlClassBuilder {

    public enum TypeKind { CLASS("class"), INTERFACE("interface"), ENUM("enum"), ABSTRACT_CLASS("abstract class");
        final String keyword;
        TypeKind(String keyword) { this.keyword = keyword; }
    }

    public enum Relation {
        EXTENDS("<|--"),
        IMPLEMENTS("<|.."),
        COMPOSITION("*--"),
        AGGREGATION("o--"),
        ASSOCIATION("-->");
        final String arrow;
        Relation(String arrow) { this.arrow = arrow; }
    }

    public static final class TypeSpec {
        private final TypeKind kind;
        private final String name;
        private final List<String> members = new ArrayList<>();

        TypeSpec(TypeKind kind, String name) {
            this.kind = Objects.requireNonNull(kind, "kind cannot be null");
            this.name = Objects.requireNonNull(name, "name cannot be null");
        }

        public TypeSpec field(char visibility, String name, String type) {
            members.add("  " + visibility + name + " : " + type);
            return this;
        }

        public TypeSpec method(char visibility, String signature, String returnType) {
            members.add("  " + visibility + signature + " : " + returnType);
            return this;
        }

        String render() {
            StringBuilder sb = new StringBuilder();
            sb.append(kind.keyword).append(' ').append(name).append(" {\n");
            for (String m : members) sb.append(m).append('\n');
            sb.append('}');
            return sb.toString();
        }
    }

    private final List<TypeSpec> types = new ArrayList<>();
    private final List<String> relations = new ArrayList<>();

    public PlantUmlClassBuilder addType(TypeKind kind, String name, java.util.function.Consumer<TypeSpec> config) {
        TypeSpec spec = new TypeSpec(kind, name);
        if (config != null) config.accept(spec);
        types.add(spec);
        return this;
    }

    public PlantUmlClassBuilder relate(String left, Relation relation, String right, String label) {
        String line = left + " " + relation.arrow + " " + right;
        if (label != null && !label.isBlank()) {
            line += " : " + label;
        }
        relations.add(line);
        return this;
    }

    public String build() {
        StringBuilder sb = new StringBuilder("@startuml\n");
        for (TypeSpec t : types) {
            sb.append(t.render()).append('\n');
        }
        for (String r : relations) {
            sb.append(r).append('\n');
        }
        sb.append("@enduml");
        return sb.toString();
    }
}
