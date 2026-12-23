package com.msp.sql.seedgen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlSeedFixtureGeneratorTest {

    @Test
    void generatesMultiRowInsertWithEscapingAndNulls() {
        String sql = new SqlSeedFixtureGenerator("users")
                .column("id", i -> i)
                .column("name", i -> i == 2 ? "O'Brien" : "user_" + i)
                .column("bio", i -> i == 1 ? null : "active")
                .generateInsertSql(2);

        assertTrue(sql.startsWith("INSERT INTO users (id, name, bio) VALUES"));
        assertTrue(sql.contains("(1, 'user_1', NULL)"));
        assertTrue(sql.contains("(2, 'O''Brien', 'active');"));
    }

    @Test
    void rejectsNonPositiveRowCount() {
        var gen = new SqlSeedFixtureGenerator("t").column("id", i -> i);
        assertThrows(IllegalArgumentException.class, () -> gen.generateInsertSql(0));
    }

    @Test
    void rejectsEmptyColumns() {
        assertThrows(IllegalStateException.class, () -> new SqlSeedFixtureGenerator("t").generateInsertSql(1));
    }
}
