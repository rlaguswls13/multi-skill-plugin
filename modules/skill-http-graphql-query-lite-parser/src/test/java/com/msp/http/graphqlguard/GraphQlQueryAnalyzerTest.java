package com.msp.http.graphqlguard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GraphQlQueryAnalyzerTest {

    @Test
    void analyzesStandardQueryDepthFieldsAliasesAndComplexity() {
        String query = """
                query GetUser($id: ID!) {
                  primaryUser: user(id: $id) {
                    id
                    name
                    posts(first: 10) {
                      title
                      comments {
                        body
                      }
                    }
                  }
                }
                """;

        GraphQlQueryMetrics m = GraphQlQueryAnalyzer.analyze(query);
        assertEquals(4, m.maxDepth());
        assertEquals(7, m.fieldCount());
        assertEquals(1, m.aliasCount());
        assertEquals(8, m.complexityCost()); // 7 fields * 1 + 1 alias * 1
        assertEquals(1, m.operationCount());
        assertEquals(0, m.fragmentCount());
    }

    @Test
    void rejectsExcessiveNestingDepthDosQuery() {
        String deepQuery = "{ a { b { c { d { e { f { id } } } } } } }";
        GraphQlGuardPolicy policy = GraphQlGuardPolicy.builder().maxDepth(4).build();

        GraphQlGuardDecision decision = GraphQlQueryAnalyzer.evaluate(deepQuery, policy);
        assertFalse(decision.allowed());
        assertEquals(7, decision.metrics().maxDepth());
        assertTrue(decision.violations().stream().anyMatch(v -> v.startsWith("MAX_DEPTH_EXCEEDED")));
    }

    @Test
    void rejectsAliasAmplificationDosQuery() {
        String aliasBomb = """
                {
                  a1: login(user: "admin") { token }
                  a2: login(user: "admin") { token }
                  a3: login(user: "admin") { token }
                  a4: login(user: "admin") { token }
                }
                """;
        GraphQlGuardPolicy policy = GraphQlGuardPolicy.builder()
                .maxAliases(2)
                .build();

        GraphQlGuardDecision decision = GraphQlQueryAnalyzer.evaluate(aliasBomb, policy);
        assertFalse(decision.allowed());
        assertEquals(4, decision.metrics().aliasCount());
        assertTrue(decision.violations().stream().anyMatch(v -> v.startsWith("MAX_ALIASES_EXCEEDED")));
    }

    @Test
    void ignoresBracesAndColonsInsideCommentsStringsBlockStringsAndArguments() {
        String query = """
                # comment with { fake: nested { braces } }
                query Search($q: String = "foo: { bar }") {
                  search(
                    filter: { query: "a: b { c }", note: \"\"\"block { x: y }\"\"\" }
                  ) @include(if: true) {
                    id
                    title
                  }
                }
                """;

        GraphQlQueryMetrics m = GraphQlQueryAnalyzer.analyze(query);
        assertEquals(2, m.maxDepth());
        assertEquals(3, m.fieldCount());
        assertEquals(0, m.aliasCount());
    }

    @Test
    void appliesCustomFieldWeightsAndComplexityBudget() {
        String query = """
                {
                  users {
                    id
                    orders {
                      items {
                        sku
                      }
                    }
                  }
                }
                """;
        GraphQlGuardPolicy policy = GraphQlGuardPolicy.builder()
                .fieldWeight("users", 10)
                .fieldWeight("orders", 15)
                .fieldWeight("items", 20)
                .maxComplexity(40)
                .build();

        GraphQlGuardDecision decision = GraphQlQueryAnalyzer.evaluate(query, policy);
        assertFalse(decision.allowed());
        // users(10) + id(1) + orders(15) + items(20) + sku(1) = 47
        assertEquals(47, decision.metrics().complexityCost());
        assertTrue(decision.violations().stream().anyMatch(v -> v.startsWith("MAX_COMPLEXITY_EXCEEDED")));
    }

    @Test
    void resolvesNamedFragmentsAndRejectsCyclicFragmentDos() {
        String validFrag = """
                query {
                  user {
                    ...UserCore
                  }
                }
                fragment UserCore on User {
                  id
                  profile {
                    avatarUrl
                  }
                }
                """;
        GraphQlQueryMetrics m = GraphQlQueryAnalyzer.analyze(validFrag);
        assertEquals(3, m.maxDepth());
        assertEquals(4, m.fieldCount());
        assertEquals(1, m.fragmentCount());

        String cyclicFrag = """
                query { user { ...A } }
                fragment A on User { ...B }
                fragment B on User { ...A }
                """;
        GraphQlGuardDecision decision = GraphQlQueryAnalyzer.evaluate(cyclicFrag);
        assertFalse(decision.allowed());
        assertTrue(decision.violations().get(0).contains("Cyclic fragment spread"));
    }

    @Test
    void rejectsMalformedOrOversizedQueries() {
        assertFalse(GraphQlQueryAnalyzer.evaluate("").allowed());
        assertFalse(GraphQlQueryAnalyzer.evaluate("{ user { id ").allowed());
        assertFalse(GraphQlQueryAnalyzer.evaluate("{}").allowed());

        GraphQlGuardPolicy tight = GraphQlGuardPolicy.builder().maxQueryLength(10).build();
        GraphQlGuardDecision tooLong = GraphQlQueryAnalyzer.evaluate("{ user { id name } }", tight);
        assertFalse(tooLong.allowed());
        assertTrue(tooLong.violations().get(0).startsWith("MAX_QUERY_LENGTH_EXCEEDED"));
    }
}
