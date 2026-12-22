package com.msp.dsl.plantuml;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlantUmlClassBuilderTest {

    @Test
    void buildsClassesInterfacesAndRelationships() {
        String uml = new PlantUmlClassBuilder()
                .addType(PlantUmlClassBuilder.TypeKind.INTERFACE, "Repository", t -> t.method('+', "findById(id)", "Optional"))
                .addType(PlantUmlClassBuilder.TypeKind.CLASS, "OrderRepo", t -> t.field('-', "ds", "DataSource"))
                .relate("Repository", PlantUmlClassBuilder.Relation.IMPLEMENTS, "OrderRepo", "implements")
                .build();

        assertTrue(uml.startsWith("@startuml\n"));
        assertTrue(uml.contains("interface Repository"));
        assertTrue(uml.contains("-ds : DataSource"));
        assertTrue(uml.contains("Repository <|.. OrderRepo : implements"));
        assertTrue(uml.endsWith("@enduml"));
    }

    @Test
    void supportsEnumsAndUnlabeledRelations() {
        String uml = new PlantUmlClassBuilder()
                .addType(PlantUmlClassBuilder.TypeKind.ENUM, "Status", null)
                .relate("Order", PlantUmlClassBuilder.Relation.ASSOCIATION, "Status", null)
                .build();
        assertTrue(uml.contains("enum Status"));
        assertTrue(uml.contains("Order --> Status"));
    }

    @Test
    void rejectsNullTypeName() {
        assertThrows(NullPointerException.class,
                () -> new PlantUmlClassBuilder().addType(PlantUmlClassBuilder.TypeKind.CLASS, null, null));
    }
}
