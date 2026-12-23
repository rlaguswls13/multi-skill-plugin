package com.msp.text.grok;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LogGrokPatternMatcherTest {

    @Test
    void extractsNamedFieldsFromStructuredLog() {
        var grok = LogGrokPatternMatcher.compile(
                "%{TIMESTAMP_ISO8601:ts} %{LOGLEVEL:level} %{IP:client} %{INT:status} %{GREEDYDATA:msg}");
        var fields = grok.match("2026-12-23T09:00:00Z ERROR 10.0.0.5 503 Upstream timeout").orElseThrow();
        assertEquals("ERROR", fields.get("level"));
        assertEquals("10.0.0.5", fields.get("client"));
        assertEquals("503", fields.get("status"));
        assertEquals("Upstream timeout", fields.get("msg"));
    }

    @Test
    void supportsCustomPatterns() {
        var grok = LogGrokPatternMatcher.compile("req=%{REQID:id}", Map.of("REQID", "REQ-[0-9]{4}"));
        assertEquals("REQ-1234", grok.match("req=REQ-1234").orElseThrow().get("id"));
        assertTrue(grok.match("req=BAD").isEmpty());
    }

    @Test
    void rejectsUnknownPatternName() {
        assertThrows(IllegalArgumentException.class, () -> LogGrokPatternMatcher.compile("%{NO_SUCH:x}"));
    }
}
