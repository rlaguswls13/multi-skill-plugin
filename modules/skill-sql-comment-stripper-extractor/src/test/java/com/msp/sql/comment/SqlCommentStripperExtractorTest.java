package com.msp.sql.comment;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlCommentStripperExtractorTest {

    @Test
    void stripsCommentsAndExtractsOptimizerHints() {
        String sql = "SELECT /*+ INDEX(u idx_email) */ * FROM users -- fetch all\nWHERE note = 'keep -- literal /* ok */' /* trailing */";
        var res = SqlCommentStripperExtractor.stripAndExtract(sql);
        assertEquals(List.of("INDEX(u idx_email)"), res.optimizerHints());
        assertEquals(List.of("fetch all", "trailing"), res.removedComments());
        assertTrue(res.strippedSql().contains("'keep -- literal /* ok */'"));
        assertFalse(res.strippedSql().contains("fetch all"));
    }

    @Test
    void preservesEscapedSingleQuotes() {
        String sql = "SELECT 'it''s -- not a comment' FROM dual";
        var res = SqlCommentStripperExtractor.stripAndExtract(sql);
        assertEquals(sql, res.strippedSql());
        assertTrue(res.removedComments().isEmpty());
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> SqlCommentStripperExtractor.stripAndExtract(null));
    }
}
