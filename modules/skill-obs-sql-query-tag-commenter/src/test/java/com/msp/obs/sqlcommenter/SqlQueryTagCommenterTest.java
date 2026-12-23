package com.msp.obs.sqlcommenter;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SqlQueryTagCommenterTest {

    @Test
    void annotatesAndParsesSqlCommenterTagsInSortedOrder() {
        String sql = "SELECT * FROM orders WHERE id = 1;";
        String tagged = SqlQueryTagCommenter.annotate(sql, Map.of(
                "service", "order-api",
                "action", "get order",
                "traceparent", "00-abc-def-01"
        ));
        assertTrue(tagged.endsWith("/*action='get%20order',service='order-api',traceparent='00-abc-def-01'*/;"));
        var parsed = SqlQueryTagCommenter.parseComment(tagged);
        assertEquals("get order", parsed.get("action"));
        assertEquals("order-api", parsed.get("service"));
    }

    @Test
    void returnsUnchangedSqlWhenTagsEmpty() {
        assertEquals("SELECT 1", SqlQueryTagCommenter.annotate("SELECT 1", Map.of()));
    }

    @Test
    void returnsEmptyMapWhenNoCommentPresent() {
        assertTrue(SqlQueryTagCommenter.parseComment("SELECT 1").isEmpty());
    }
}
