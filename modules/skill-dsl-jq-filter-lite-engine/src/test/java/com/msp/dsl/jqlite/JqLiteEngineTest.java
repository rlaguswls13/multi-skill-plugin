package com.msp.dsl.jqlite;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JqLiteEngineTest {

    private static Map<String, Object> samplePayload() {
        return Map.of(
                "env", "prod",
                "items", List.of(
                        Map.of("name", "alpha", "price", 12, "active", true),
                        Map.of("name", "beta", "price", 5, "active", false),
                        Map.of("name", "gamma", "price", 20, "active", true)
                )
        );
    }

    @Test
    void streamsIterateSelectAndProjectFields() {
        List<Object> activeNames = JqLiteEngine.eval(
                ".items[] | select(.active == true) | .name",
                samplePayload()
        );
        assertEquals(List.of("alpha", "gamma"), activeNames);
    }

    @Test
    void evaluatesKeysAndLengthBuiltins() {
        Object keys = JqLiteEngine.evalSingle("keys", samplePayload());
        assertEquals(List.of("env", "items"), keys);
        assertEquals(3, JqLiteEngine.evalSingle(".items | length", samplePayload()));
        assertEquals(4, JqLiteEngine.evalSingle(".env | length", samplePayload()));
    }

    @Test
    void evaluatesMapAndArrayObjectConstruction() {
        Object doubled = JqLiteEngine.evalSingle(".items | map(.price * 2)", samplePayload());
        assertEquals(List.of(24L, 10L, 40L), doubled);

        Object summaries = JqLiteEngine.evalSingle(
                "[.items[] | select(.price >= 10) | {title: .name, cost: .price}]",
                samplePayload()
        );
        assertEquals(
                List.of(
                        Map.of("title", "alpha", "cost", 12),
                        Map.of("title", "gamma", "cost", 20)
                ),
                summaries
        );
    }

    @Test
    void supportsNegativeIndexingCommaAndBooleanLogic() {
        assertEquals("gamma", JqLiteEngine.evalSingle(".items[-1].name", samplePayload()));
        assertEquals(
                List.of("alpha", "gamma"),
                JqLiteEngine.eval(".items[0].name, .items[2].name", samplePayload())
        );
        assertEquals(
                List.of("beta"),
                JqLiteEngine.eval(".items[] | select(.active == false or .price < 10) | .name", samplePayload())
        );
    }

    @Test
    void supportsOptionalNavigationAndCompiledFilterReuse() {
        JqFilter filter = JqLiteEngine.compile(".items[]? | .name");
        assertEquals(List.of("alpha", "beta", "gamma"), filter.apply(samplePayload()));
        assertEquals(List.of(), filter.apply(Map.of("items", "not-a-list")));
    }

    @Test
    void rejectsInvalidSyntaxAndRuntimeTypeErrors() {
        assertThrows(JqException.class, () -> JqLiteEngine.compile(""));
        assertThrows(JqException.class, () -> JqLiteEngine.compile(".items[] | select("));
        assertThrows(JqException.class, () -> JqLiteEngine.eval(".items[]", Map.of("items", 123)));
        assertThrows(JqException.class, () -> JqLiteEngine.evalSingle(".items[]", samplePayload()));
        assertThrows(JqException.class, () -> JqLiteEngine.eval("unknownBuiltin", samplePayload()));
    }
}
