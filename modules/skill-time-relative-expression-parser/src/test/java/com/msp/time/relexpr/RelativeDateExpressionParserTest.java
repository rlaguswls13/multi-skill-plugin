package com.msp.time.relexpr;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class RelativeDateExpressionParserTest {

    private final LocalDate base = LocalDate.of(2026, 12, 23); // Wednesday

    @Test
    void resolvesOffsetsAndKeywords() {
        assertEquals(LocalDate.of(2026, 12, 16), RelativeDateExpressionParser.resolve("-7d", base));
        assertEquals(LocalDate.of(2027, 1, 6), RelativeDateExpressionParser.resolve("+2w", base));
        assertEquals(LocalDate.of(2026, 12, 31), RelativeDateExpressionParser.resolve("end of month", base));
        assertEquals(LocalDate.of(2026, 1, 1), RelativeDateExpressionParser.resolve("start of year", base));
    }

    @Test
    void resolvesNextAndLastDayOfWeek() {
        assertEquals(LocalDate.of(2026, 12, 28), RelativeDateExpressionParser.resolve("next monday", base));
        assertEquals(LocalDate.of(2026, 12, 18), RelativeDateExpressionParser.resolve("last friday", base));
    }

    @Test
    void rejectsUnknownExpression() {
        assertThrows(IllegalArgumentException.class,
                () -> RelativeDateExpressionParser.resolve("sometime soon", base));
    }
}
