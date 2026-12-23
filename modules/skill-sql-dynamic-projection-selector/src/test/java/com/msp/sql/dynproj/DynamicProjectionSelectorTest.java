package com.msp.sql.dynproj;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DynamicProjectionSelectorTest {

    @Test
    void mapsAllowedDtoFieldsAndFallsBackToDefaults() {
        var sel = new DynamicProjectionSelector(
                Map.of("id", "u.id", "displayName", "u.display_name", "email", "u.email"),
                List.of("id", "displayName"));
        assertEquals("u.id AS id, u.email AS email", sel.buildSelectClause(List.of("id", "email"), true));
        assertEquals("u.id AS id, u.display_name AS displayName", sel.buildSelectClause(List.of(), true));
    }

    @Test
    void rejectsUnknownFieldInStrictModeAndSkipsInLenientMode() {
        var sel = new DynamicProjectionSelector(Map.of("id", "id"), List.of("id"));
        assertThrows(IllegalArgumentException.class,
                () -> sel.buildSelectClause(List.of("id", "password_hash"), true));
        assertEquals("id", sel.buildSelectClause(List.of("id", "password_hash"), false));
    }

    @Test
    void rejectsUnsafeColumnMappingAtConstruction() {
        assertThrows(IllegalArgumentException.class,
                () -> new DynamicProjectionSelector(Map.of("id", "1; DROP TABLE users"), List.of("id")));
    }
}
