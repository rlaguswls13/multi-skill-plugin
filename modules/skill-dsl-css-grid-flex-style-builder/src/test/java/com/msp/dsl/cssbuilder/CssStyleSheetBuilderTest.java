package com.msp.dsl.cssbuilder;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CssStyleSheetBuilderTest {

    @Test
    void buildsFlexAndGridRules() {
        String css = new CssStyleSheetBuilder()
                .rule(".toolbar", r -> r.flex("row", "space-between", "center", "12px"))
                .rule(".cards", r -> r.grid("repeat(3, 1fr)", "16px"))
                .build();
        assertTrue(css.contains("display: flex;"));
        assertTrue(css.contains("justify-content: space-between;"));
        assertTrue(css.contains("grid-template-columns: repeat(3, 1fr);"));
    }

    @Test
    void buildsNestedMediaQueryBlock() {
        String css = new CssStyleSheetBuilder()
                .media("(max-width: 768px)", m -> m.rule(".cards", r -> r.grid("1fr", "8px")))
                .build();
        assertTrue(css.startsWith("@media (max-width: 768px) {"));
        assertTrue(css.contains("  .cards {"));
        assertTrue(css.contains("    grid-template-columns: 1fr;"));
    }

    @Test
    void rejectsBraceInjectionOrBlankSelectors() {
        assertThrows(IllegalArgumentException.class,
                () -> new CssStyleSheetBuilder().rule("  ", r -> r.prop("color", "red")));
        assertThrows(IllegalArgumentException.class,
                () -> new CssStyleSheetBuilder().rule(".a", r -> r.prop("color", "red; } body {")));
    }
}
