package com.msp.sql.paraminliner;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlBindParamInlinerTest {

    @Test
    void inlinesStringsNumbersBooleansDatesAndNulls() {
        String sql = "INSERT INTO orders (customer, amount, paid, order_date, created_at, note) VALUES (?, ?, ?, ?, ?, ?)";
        String rendered = SqlBindParamInliner.inline(
                sql,
                "O'Brien",
                new BigDecimal("12500.50"),
                true,
                LocalDate.of(2026, 4, 8),
                Instant.parse("2026-04-08T12:34:56Z"),
                null
        );

        assertEquals(
                "INSERT INTO orders (customer, amount, paid, order_date, created_at, note) "
                        + "VALUES ('O''Brien', 12500.50, TRUE, '2026-04-08', '2026-04-08T12:34:56Z', NULL)",
                rendered);
    }

    @Test
    void doesNotCorruptQuestionMarksInsideStringLiteralsOrComments() {
        String sql = "/* why? */ SELECT * FROM faq WHERE title = 'What''s up?' AND body = ? -- check? \nAND id = ?";
        String rendered = SqlBindParamInliner.inline(sql, "hello?", 42L);

        assertEquals(
                "/* why? */ SELECT * FROM faq WHERE title = 'What''s up?' AND body = 'hello?' -- check? \nAND id = 42",
                rendered);
    }

    @Test
    void formatsEnumsAndByteArrays() {
        enum Status { ACTIVE }

        String sql = "UPDATE tokens SET status = ?, digest = ? WHERE id = ?";
        String rendered = SqlBindParamInliner.inline(sql, Status.ACTIVE, new byte[]{(byte) 0xDE, (byte) 0xAD}, 7);

        assertEquals("UPDATE tokens SET status = 'ACTIVE', digest = X'dead' WHERE id = 7", rendered);
    }

    @Test
    void throwsOnPlaceholderCountMismatchInStrictMode() {
        String sql = "SELECT * FROM users WHERE id = ? AND tenant_id = ?";

        assertThrows(IllegalArgumentException.class, () -> SqlBindParamInliner.inline(sql, 1L));
        assertThrows(IllegalArgumentException.class, () -> SqlBindParamInliner.inline(sql, 1L, 2L, 3L));
        assertThrows(IllegalArgumentException.class, () -> SqlBindParamInliner.inline((String) null, 1L));
    }

    @Test
    void supportsLenientModeWhenFewerParametersAreProvided() {
        String sql = "SELECT * FROM users WHERE tenant_id = ? AND status = ? AND deleted = ?";
        String rendered = SqlBindParamInliner.inlineLenient(sql, Arrays.asList(10L, null));

        assertEquals("SELECT * FROM users WHERE tenant_id = 10 AND status = NULL AND deleted = ?", rendered);
    }

    @Test
    void handlesQueriesWithZeroPlaceholders() {
        String sql = "SELECT COUNT(*) FROM users WHERE note = 'ok?'";
        assertEquals(sql, SqlBindParamInliner.inline(sql, List.of()));
    }
}
