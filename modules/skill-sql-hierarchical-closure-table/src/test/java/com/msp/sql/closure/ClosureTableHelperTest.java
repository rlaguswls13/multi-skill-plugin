package com.msp.sql.closure;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClosureTableHelperTest {

    @Test
    void maintainsTransitiveClosureForAncestorsAndDescendants() {
        var ct = new ClosureTableHelper();
        ct.addRoot("cat-root");
        ct.addChild("cat-root", "cat-elec");
        ct.addChild("cat-elec", "cat-laptop");

        assertEquals(List.of("cat-elec", "cat-laptop"), ct.descendantsOf("cat-root"));
        assertEquals(List.of("cat-root", "cat-elec"), ct.ancestorsOf("cat-laptop"));
        assertEquals(6, ct.allEdges().size());
    }

    @Test
    void generatesInsertChildSqlTemplate() {
        String sql = ClosureTableHelper.insertChildSql("category_closure");
        assertTrue(sql.contains("INSERT INTO category_closure"));
        assertTrue(sql.contains("UNION ALL SELECT ?, ?, 0"));
    }

    @Test
    void rejectsUnknownParentOrSelfLoop() {
        var ct = new ClosureTableHelper();
        ct.addRoot("a");
        assertThrows(IllegalArgumentException.class, () -> ct.addChild("a", "a"));
        assertThrows(IllegalArgumentException.class, () -> ct.addChild("missing", "b"));
    }
}
