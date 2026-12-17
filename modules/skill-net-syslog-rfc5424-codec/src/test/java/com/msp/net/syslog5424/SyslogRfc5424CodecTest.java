package com.msp.net.syslog5424;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SyslogRfc5424CodecTest {

    @Test
    void encodesAndParsesStructuredSyslogMessage() {
        var msg = new SyslogRfc5424Codec.SyslogMessage(
                16, 5, 1, Instant.parse("2026-01-01T12:00:00Z"),
                "web01.prod", "payments", "4210", "TX01",
                Map.of("meta@32473", Map.of("user", "alice", "note", "a\"b]c")),
                "Order settled");
        String wire = SyslogRfc5424Codec.encode(msg);
        assertTrue(wire.startsWith("<133>1 2026-01-01T12:00:00Z web01.prod payments 4210 TX01 "));

        var parsed = SyslogRfc5424Codec.parse(wire);
        assertEquals(16, parsed.facility());
        assertEquals(5, parsed.severity());
        assertEquals("alice", parsed.structuredData().get("meta@32473").get("user"));
        assertEquals("a\"b]c", parsed.structuredData().get("meta@32473").get("note"));
        assertEquals("Order settled", parsed.message());
    }

    @Test
    void parsesNilStructuredData() {
        String raw = "<34>1 2026-01-01T00:00:00Z host app - - - Simple alert";
        var parsed = SyslogRfc5424Codec.parse(raw);
        assertEquals(4, parsed.facility());
        assertEquals(2, parsed.severity());
        assertTrue(parsed.structuredData().isEmpty());
        assertNull(parsed.procId());
        assertEquals("Simple alert", parsed.message());
    }

    @Test
    void rejectsMalformedHeader() {
        assertThrows(IllegalArgumentException.class, () -> SyslogRfc5424Codec.parse("no-pri"));
        assertThrows(IllegalArgumentException.class, () -> SyslogRfc5424Codec.parse("<1>1 2026-01-01T00:00:00Z"));
    }
}
