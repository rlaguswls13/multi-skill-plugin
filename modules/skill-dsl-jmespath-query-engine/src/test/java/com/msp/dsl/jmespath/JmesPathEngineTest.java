package com.msp.dsl.jmespath;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JmesPathEngineTest {

    private static Map<String, Object> sampleCatalog() {
        return Map.of(
                "store", "MSP Books",
                "items", List.of(
                        Map.of("name", "Java 21 Guide", "price", 35, "active", true),
                        Map.of("name", "Short Note", "price", 8, "active", true),
                        Map.of("name", "Legacy Spec", "price", 25, "active", false),
                        Map.of("name", "DSL Handbook", "price", 18, "active", true)
                )
        );
    }

    @Test
    void projectsListWildcardAndSlicing() {
        Map<String, Object> data = sampleCatalog();
        assertEquals(
                List.of("Java 21 Guide", "Short Note", "Legacy Spec", "DSL Handbook"),
                JmesPathEngine.search("items[*].name", data)
        );
        assertEquals(
                List.of("Java 21 Guide", "Short Note"),
                JmesPathEngine.search("items[0:2] | [*].name", data)
        );
        assertEquals("DSL Handbook", JmesPathEngine.search("items[-1].name", data));
    }

    @Test
    void filtersByComparisonAndChainsWithPipe() {
        Map<String, Object> data = sampleCatalog();
        assertEquals(
                List.of("Java 21 Guide", "Legacy Spec", "DSL Handbook"),
                JmesPathEngine.search("items[?price > 10].name", data)
        );
        assertEquals(
                List.of("Java 21 Guide", "DSL Handbook"),
                JmesPathEngine.search("items[?price > `10` && active == `true`].name", data)
        );
        assertEquals("Java 21 Guide", JmesPathEngine.search("items[?price > 10].name | [0]", data));
    }

    @Test
    void buildsMultiSelectHashAndList() {
        Map<String, Object> data = sampleCatalog();
        Object result = JmesPathEngine.search(
                "items[?price >= 20].{title: name, cost: price}",
                data
        );
        assertEquals(
                List.of(
                        Map.of("title", "Java 21 Guide", "cost", 35),
                        Map.of("title", "Legacy Spec", "cost", 25)
                ),
                result
        );
        assertEquals(List.of("MSP Books", 4), JmesPathEngine.search("[store, length(items)]", data));
    }

    @Test
    void evaluatesSortByAndLengthFunctions() {
        Map<String, Object> data = sampleCatalog();
        assertEquals(4, JmesPathEngine.search("length(items)", data));
        assertEquals(
                List.of("Short Note", "DSL Handbook", "Legacy Spec", "Java 21 Guide"),
                JmesPathEngine.search("sort_by(items, &price) | [*].name", data)
        );
        assertEquals(
                List.of("Java 21 Guide", "Legacy Spec", "DSL Handbook", "Short Note"),
                JmesPathEngine.search("sort_by(items, &price) | reverse(@) | [*].name", data)
        );
    }

    @Test
    void supportsFlattenAndObjectProjection() {
        Map<String, Object> data = Map.of(
                "groups", List.of(List.of("a", "b"), List.of("c")),
                "services", Map.of(
                        "auth", Map.of("port", 8081),
                        "billing", Map.of("port", 8082)
                )
        );
        assertEquals(List.of("a", "b", "c"), JmesPathEngine.search("groups[]", data));
        @SuppressWarnings("unchecked")
        List<Integer> ports = (List<Integer>) JmesPathEngine.search("services.*.port", data);
        assertEquals(2, ports.size());
        assertTrue(ports.containsAll(List.of(8081, 8082)));
    }

    @Test
    void rejectsMalformedQueriesAndInvalidFunctionArgs() {
        assertThrows(JmesPathException.class, () -> JmesPathEngine.compile(""));
        assertThrows(JmesPathException.class, () -> JmesPathEngine.compile("items[?price >"));
        assertThrows(JmesPathException.class, () -> JmesPathEngine.search("unknownFn(items)", sampleCatalog()));
        assertThrows(JmesPathException.class, () -> JmesPathEngine.search("sort_by(items, price)", sampleCatalog()));
    }
}
