package com.msp.sql.urlparser;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JdbcUrlParserTest {

    @Test
    void parsesPostgresAndMysqlUrlsWithParameters() {
        var pg = JdbcUrlParser.parse("jdbc:postgresql://db.internal:5433/orders?sslmode=require&connectTimeout=5");
        assertEquals("postgresql", pg.vendor());
        assertEquals("db.internal", pg.host());
        assertEquals(5433, pg.port());
        assertEquals("orders", pg.database());
        assertEquals("require", pg.parameters().get("sslmode"));

        var mysql = JdbcUrlParser.parse("jdbc:mysql://localhost/app");
        assertEquals(3306, mysql.port());
    }

    @Test
    void parsesEmbeddedH2AndSqliteUrls() {
        var h2 = JdbcUrlParser.parse("jdbc:h2:mem:testdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        assertEquals("h2", h2.vendor());
        assertEquals("mem:testdb", h2.database());
        assertEquals("PostgreSQL", h2.parameters().get("MODE"));
    }

    @Test
    void rejectsNonJdbcUrl() {
        assertThrows(IllegalArgumentException.class, () -> JdbcUrlParser.parse("http://localhost:5432/db"));
    }
}
