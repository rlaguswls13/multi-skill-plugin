package com.msp.fmt.gqldiff;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GraphQlSdlSchemaDiffTest {

    @Test
    void detectsBreakingFieldRemovalAndTypeChange() {
        String v1 = """
                type User {
                  id: ID!
                  name: String!
                  age: Int
                }
                """;
        String v2 = """
                type User {
                  id: ID!
                  name: String
                  email: String
                }
                """;
        var changes = GraphQlSdlSchemaDiff.diff(v1, v2);
        assertEquals(2, changes.stream().filter(GraphQlSdlSchemaDiff.SchemaChange::breaking).count());
        assertEquals(1, changes.stream().filter(c -> !c.breaking()).count());
    }

    @Test
    void detectsAddedAndRemovedTypes() {
        var changes = GraphQlSdlSchemaDiff.diff("type A { id: ID! }", "type B { id: ID! }");
        assertTrue(changes.stream().anyMatch(c -> c.breaking() && c.description().contains("Removed type A")));
        assertTrue(changes.stream().anyMatch(c -> !c.breaking() && c.description().contains("Added type B")));
    }

    @Test
    void handlesEmptySdl() {
        assertTrue(GraphQlSdlSchemaDiff.diff("", "").isEmpty());
    }
}
