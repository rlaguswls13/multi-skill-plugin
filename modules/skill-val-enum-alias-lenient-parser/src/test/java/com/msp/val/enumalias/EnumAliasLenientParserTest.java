package com.msp.val.enumalias;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class EnumAliasLenientParserTest {

    enum OrderStatus { PENDING, IN_PROGRESS, COMPLETED }

    @Test
    void parsesNormalizedVariantsAndCustomAliases() {
        var parser = new EnumAliasLenientParser<>(OrderStatus.class)
                .alias(OrderStatus.IN_PROGRESS, "02", "processing")
                .alias(OrderStatus.COMPLETED, "done", "ok");

        assertEquals(Optional.of(OrderStatus.IN_PROGRESS), parser.parse(" in-progress "));
        assertEquals(Optional.of(OrderStatus.IN_PROGRESS), parser.parse("02"));
        assertEquals(OrderStatus.COMPLETED, parser.parseOrThrow("DONE"));
    }

    @Test
    void returnsDefaultOrEmptyOnUnknownOrBlankInput() {
        var parser = new EnumAliasLenientParser<>(OrderStatus.class);
        assertEquals(Optional.empty(), parser.parse("  "));
        assertEquals(OrderStatus.PENDING, parser.parseOrDefault("unknown", OrderStatus.PENDING));
    }

    @Test
    void parseOrThrowFailsOnInvalidToken() {
        var parser = new EnumAliasLenientParser<>(OrderStatus.class);
        assertThrows(IllegalArgumentException.class, () -> parser.parseOrThrow("NOPE"));
    }
}
