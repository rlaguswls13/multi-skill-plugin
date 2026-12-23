package com.msp.sql.compcursor;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CompositeKeyCursorCodecTest {

    @Test
    void roundTripsMultiColumnCursorWithSpecialCharacters() {
        Map<String, String> keys = new LinkedHashMap<>();
        keys.put("created_at", "2026-12-23T01:02:03Z");
        keys.put("id", "ord=123;456");
        String token = CompositeKeyCursorCodec.encode(keys);
        assertEquals(keys, CompositeKeyCursorCodec.decode(token));
    }

    @Test
    void buildsTupleComparisonPredicate() {
        assertEquals("(created_at, id) < (?, ?)",
                CompositeKeyCursorCodec.buildTupleComparisonSql(List.of("created_at", "id"), true));
        assertEquals("(score, id) > (?, ?)",
                CompositeKeyCursorCodec.buildTupleComparisonSql(List.of("score", "id"), false));
    }

    @Test
    void rejectsUnsafeColumnIdentifiers() {
        assertThrows(IllegalArgumentException.class,
                () -> CompositeKeyCursorCodec.buildTupleComparisonSql(List.of("id; DROP TABLE x"), false));
    }
}
