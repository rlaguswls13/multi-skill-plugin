package com.msp.sql.temporal;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TemporalAsOfQueryBuilderTest {

    @Test
    void buildsAnsiSystemTimeAsOfQuery() {
        Instant ts = Instant.parse("2026-01-01T00:00:00Z");
        var q = TemporalAsOfQueryBuilder.buildAsOf("prices", List.of("sku", "amount"), ts,
                TemporalAsOfQueryBuilder.Dialect.ANSI_SYSTEM_TIME, null, null);
        assertEquals("SELECT sku, amount FROM prices FOR SYSTEM_TIME AS OF ?", q.sql());
        assertEquals(List.of(ts), q.parameters());
    }

    @Test
    void buildsPortableValidRangeQuery() {
        Instant ts = Instant.parse("2026-01-01T00:00:00Z");
        var q = TemporalAsOfQueryBuilder.buildAsOf("prices", List.of(), ts,
                TemporalAsOfQueryBuilder.Dialect.PORTABLE_RANGE, "eff_from", "eff_to");
        assertEquals("SELECT * FROM prices WHERE eff_from <= ? AND (eff_to IS NULL OR eff_to > ?)", q.sql());
        assertEquals(2, q.parameters().size());
    }

    @Test
    void rejectsUnsafeIdentifierAndInvertedRange() {
        Instant t1 = Instant.parse("2026-01-02T00:00:00Z");
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        assertThrows(IllegalArgumentException.class,
                () -> TemporalAsOfQueryBuilder.buildBetween("prices", List.of(), t1, t0));
        assertThrows(IllegalArgumentException.class,
                () -> TemporalAsOfQueryBuilder.buildAsOf("prices; DROP TABLE x", List.of(), t0,
                        TemporalAsOfQueryBuilder.Dialect.ANSI_SYSTEM_TIME, null, null));
    }
}
