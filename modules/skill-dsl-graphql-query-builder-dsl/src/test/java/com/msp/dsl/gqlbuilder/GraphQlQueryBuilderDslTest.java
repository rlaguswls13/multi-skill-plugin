package com.msp.dsl.gqlbuilder;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GraphQlQueryBuilderDslTest {

    @Test
    void buildsNestedQueryWithVariablesAndArguments() {
        String gql = GraphQlQueryBuilderDsl.query("GetUser")
                .variable("id", "ID!")
                .field("user", u -> u
                        .arg("id", "$id")
                        .field("id")
                        .field("name")
                        .field("orders", o -> o.arg("limit", 5).field("total")))
                .build();

        assertTrue(gql.startsWith("query GetUser($id: ID!) {"));
        assertTrue(gql.contains("user(id: $id) {"));
        assertTrue(gql.contains("orders(limit: 5) {"));
    }

    @Test
    void buildsMutationWithStringEscapingAndAliases() {
        String gql = GraphQlQueryBuilderDsl.mutation("CreateNote")
                .field("createNote", f -> f
                        .arg("title", "Hello \"World\"")
                        .aliasField("noteId", "id", null))
                .build();

        assertTrue(gql.contains("mutation CreateNote {"));
        assertTrue(gql.contains("title: \"Hello \\\"World\\\"\""));
        assertTrue(gql.contains("noteId: id"));
    }

    @Test
    void supportsAnonymousQueryWithoutVariables() {
        String gql = GraphQlQueryBuilderDsl.query(null).field("ping", f -> {}).build();
        assertEquals("query {\n  ping\n}", gql);
    }
}
