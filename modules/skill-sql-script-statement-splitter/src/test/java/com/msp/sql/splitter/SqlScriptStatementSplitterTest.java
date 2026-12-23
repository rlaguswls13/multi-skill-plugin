package com.msp.sql.splitter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlScriptStatementSplitterTest {

    @Test
    void splitsStatementsPreservingSemicolonsInsideStringsAndDollarBlocks() {
        String script = """
                INSERT INTO logs VALUES ('a;b;c');
                CREATE FUNCTION f() RETURNS int AS $$ BEGIN RETURN 1; END; $$ LANGUAGE plpgsql;
                SELECT 1;
                """;
        var stmts = SqlScriptStatementSplitter.split(script);
        assertEquals(3, stmts.size());
        assertTrue(stmts.get(0).contains("'a;b;c'"));
        assertTrue(stmts.get(1).contains("RETURN 1;"));
        assertEquals("SELECT 1", stmts.get(2));
    }

    @Test
    void supportsMysqlDelimiterDirective() {
        String script = """
                DELIMITER //
                CREATE PROCEDURE p() BEGIN SELECT 1; END//
                DELIMITER ;
                SELECT 2;
                """;
        var stmts = SqlScriptStatementSplitter.split(script);
        assertEquals(2, stmts.size());
        assertTrue(stmts.get(0).contains("SELECT 1;"));
        assertEquals("SELECT 2", stmts.get(1));
    }

    @Test
    void ignoresBlankAndCommentOnlyInput() {
        assertTrue(SqlScriptStatementSplitter.split("-- comment only\n   ").isEmpty());
    }
}
