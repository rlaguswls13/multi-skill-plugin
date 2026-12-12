package com.msp.fmt.jsontransform;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonTransformerTest {

    @Test
    @SuppressWarnings("unchecked")
    void shiftsNestedPathsRenamesFieldsAndExtractsArrays() {
        Map<String, Object> input = Map.of(
                "user", Map.of("firstName", "Jane", "lastName", "Doe"),
                "items", List.of(
                        Map.of("sku", "A1", "price", 10),
                        Map.of("sku", "B2", "price", 25)
                )
        );
        Map<String, Object> shiftSpec = Map.of(
                "user", Map.of(
                        "firstName", "profile.name.first",
                        "lastName", "profile.name.last"
                ),
                "items", Map.of(
                        "*", Map.of(
                                "sku", "skus[]",
                                "price", "prices[&]"
                        )
                )
        );

        Map<String, Object> out = JsonTransformer.shift(input, shiftSpec);
        Map<String, Object> profile = (Map<String, Object>) out.get("profile");
        assertEquals(Map.of("first", "Jane", "last", "Doe"), profile.get("name"));
        assertEquals(List.of("A1", "B2"), out.get("skus"));
        assertEquals(List.of(10, 25), out.get("prices"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void appliesDefaultsRecursivelyWithoutOverwritingPresentValues() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("name", "order-1");
        input.put("currency", null);
        input.put("meta", new LinkedHashMap<>(Map.of("source", "web")));

        Map<String, Object> defaultSpec = Map.of(
                "name", "fallback",
                "currency", "USD",
                "status", "PENDING",
                "meta", Map.of("source", "unknown", "version", 1)
        );

        Map<String, Object> out = (Map<String, Object>) JsonTransformer.applyDefaults(input, defaultSpec);
        assertEquals("order-1", out.get("name"));
        assertEquals("USD", out.get("currency"));
        assertEquals("PENDING", out.get("status"));
        assertEquals(Map.of("source", "web", "version", 1), out.get("meta"));
        // Verify input was not mutated
        assertFalse(input.containsKey("status"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void removesNestedFieldsAndWildcardListItemFields() {
        Map<String, Object> input = Map.of(
                "id", 1,
                "secret", "top-secret",
                "users", List.of(
                        Map.of("name", "Alice", "passwordHash", "xxx"),
                        Map.of("name", "Bob", "passwordHash", "yyy")
                )
        );
        Map<String, Object> removeSpec = Map.of(
                "secret", "",
                "users", Map.of("*", Map.of("passwordHash", true))
        );

        Map<String, Object> out = (Map<String, Object>) JsonTransformer.remove(input, removeSpec);
        assertFalse(out.containsKey("secret"));
        assertEquals(List.of(Map.of("name", "Alice"), Map.of("name", "Bob")), out.get("users"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executesDeclarativeMultiStepJoltPipeline() {
        Map<String, Object> input = Map.of(
                "raw_id", "ord-99",
                "amt", 500,
                "debug_token", "xyz"
        );
        List<Map<String, Object>> specList = List.of(
                Map.of("operation", "shift", "spec", Map.of(
                        "raw_id", "order.id",
                        "amt", "order.amount",
                        "debug_token", "order.debug"
                )),
                Map.of("operation", "default", "spec", Map.of(
                        "order", Map.of("currency", "KRW", "amount", 0)
                )),
                Map.of("operation", "remove", "spec", Map.of(
                        "order", Map.of("debug", "")
                ))
        );

        Map<String, Object> out = (Map<String, Object>) JsonTransformer.transform(input, specList);
        assertEquals(Map.of("id", "ord-99", "amount", 500, "currency", "KRW"), out.get("order"));
    }

    @Test
    void supportsFanOutToMultipleTargetPathsAndWildcardMapKeys() {
        Map<String, Object> input = Map.of(
                "id", 7,
                "extraA", "va",
                "extraB", "vb"
        );
        TransformSpec spec = TransformSpec.builder()
                .shift(Map.of(
                        "id", List.of("primaryId", "audit.entityId"),
                        "*", "extras.&"
                ))
                .build();

        @SuppressWarnings("unchecked")
        Map<String, Object> out = (Map<String, Object>) JsonTransformer.transform(input, spec);
        assertEquals(7, out.get("primaryId"));
        assertEquals(Map.of("entityId", 7), out.get("audit"));
        assertEquals(Map.of("extraA", "va", "extraB", "vb"), out.get("extras"));
    }

    @Test
    void rejectsInvalidOperationsAndMalformedPaths() {
        assertThrows(TransformException.class, () ->
                TransformSpec.fromList(List.of(Map.of("operation", "unknown", "spec", Map.of()))));
        assertThrows(TransformException.class, () ->
                JsonTransformer.shift(Map.of("a", 1), Map.of("a", "bad[index")));
    }
}
