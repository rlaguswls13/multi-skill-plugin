package com.msp.obs.logquery;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonLogQueryFilterTest {

    private static final String SAMPLE = """
            {"level":"INFO","service":"auth","message":"login ok","code":200}
            {"level":"ERROR","service":"pay","message":"timeout on gateway","code":504}
            {"level":"ERROR","service":"auth","message":"bad password","code":401}
            """;

    @Test
    void filtersByFieldAndMessageSubstring() {
        var logs = JsonLogQueryFilter.parseNdjson(SAMPLE);
        var res = JsonLogQueryFilter.filter(logs, "level", "ERROR", "timeout");
        assertEquals(1, res.size());
        assertEquals("pay", res.get(0).get("service"));
        assertEquals("504", res.get(0).get("code"));
    }

    @Test
    void filtersByFieldOnly() {
        var logs = JsonLogQueryFilter.parseNdjson(SAMPLE);
        assertEquals(2, JsonLogQueryFilter.filter(logs, "level", "ERROR", null).size());
    }

    @Test
    void handlesEscapedQuotesInLogMessage() {
        var obj = JsonLogQueryFilter.parseFlatJsonObject("{\"msg\":\"hi \\\"bob\\\"\",\"ok\":true}");
        assertEquals("hi \"bob\"", obj.get("msg"));
        assertEquals("true", obj.get("ok"));
        assertTrue(JsonLogQueryFilter.filter(java.util.List.of(obj), "msg", "nope", null).isEmpty());
    }
}
