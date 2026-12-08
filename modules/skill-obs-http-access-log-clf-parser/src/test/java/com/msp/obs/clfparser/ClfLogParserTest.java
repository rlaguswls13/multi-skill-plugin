package com.msp.obs.clfparser;

import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ClfLogParserTest {

    @Test
    void shouldParseStandardCommonLogFormat() {
        String line = "127.0.0.1 - frank [10/Oct/2000:13:55:36 -0700] \"GET /apache_pb.gif HTTP/1.0\" 200 2326";
        AccessLogEntry entry = ClfLogParser.parse(line);

        assertEquals("127.0.0.1", entry.clientIp());
        assertNull(entry.ident());
        assertEquals("frank", entry.authUser());
        assertEquals(2000, entry.timestamp().getYear());
        assertEquals(ZoneOffset.ofHours(-7), entry.timestamp().getOffset());
        assertEquals("GET", entry.method());
        assertEquals("/apache_pb.gif", entry.path());
        assertEquals("HTTP/1.0", entry.protocol());
        assertEquals(200, entry.statusCode());
        assertEquals(2326L, entry.bytesSent());
        assertNull(entry.referer());
        assertNull(entry.userAgent());
        assertEquals(LogFormat.COMMON, entry.format());
    }

    @Test
    void shouldParseCombinedLogFormatWithEscapedQuotesInUserAgent() {
        String line = "203.0.113.45 - - [09/Dec/2026:02:15:00 +0900] \"POST /api/v1/orders?dryRun=true HTTP/1.1\" 201 512 "
                + "\"https://shop.example.com/checkout\" \"Mozilla/5.0 (\\\"Custom\\\" Bot/2.0)\"";
        AccessLogEntry entry = ClfLogParser.parse(line);

        assertEquals("203.0.113.45", entry.clientIp());
        assertNull(entry.authUser());
        assertEquals("POST", entry.method());
        assertEquals("/api/v1/orders?dryRun=true", entry.path());
        assertEquals("HTTP/1.1", entry.protocol());
        assertEquals(201, entry.statusCode());
        assertEquals(512L, entry.bytesSent());
        assertEquals("https://shop.example.com/checkout", entry.referer());
        assertEquals("Mozilla/5.0 (\"Custom\" Bot/2.0)", entry.userAgent());
        assertEquals(LogFormat.COMBINED, entry.format());
    }

    @Test
    void shouldNormalizeDashPlaceholdersAndHandleIpv6() {
        String line = "2001:db8::1 - - [10/Oct/2026:00:00:00 +0000] \"HEAD /health HTTP/2.0\" 204 - \"-\" \"-\"";
        AccessLogEntry entry = ClfLogParser.parse(line);

        assertEquals("2001:db8::1", entry.clientIp());
        assertEquals(204, entry.statusCode());
        assertEquals(0L, entry.bytesSent());
        assertNull(entry.referer());
        assertNull(entry.userAgent());
        assertEquals(LogFormat.COMBINED, entry.format());
    }

    @Test
    void shouldHandleTryParseGracefullyOnMalformedLines() {
        assertEquals(Optional.empty(), ClfLogParser.tryParse(null));
        assertEquals(Optional.empty(), ClfLogParser.tryParse("   "));
        assertEquals(Optional.empty(), ClfLogParser.tryParse("not a valid log line"));
        assertEquals(Optional.empty(), ClfLogParser.tryParse(
                "127.0.0.1 - - [99/Bad/2026:00:00:00 +0000] \"GET / HTTP/1.1\" 200 10"));

        assertThrows(IllegalArgumentException.class, () -> ClfLogParser.parse(
                "127.0.0.1 - - [10/Oct/2026:00:00:00 +0000] \"GET / HTTP/1.1\" 999 10"));
    }

    @Test
    void shouldBatchParseMixedFormatsAndSkipBlankLines() {
        List<String> lines = List.of(
                "10.0.0.1 - - [10/Oct/2026:10:00:00 +0000] \"GET /a HTTP/1.1\" 200 100",
                "   ",
                "10.0.0.2 - admin [10/Oct/2026:10:00:01 +0000] \"DELETE /b HTTP/1.1\" 500 0 \"-\" \"curl/8.5.0\""
        );
        List<AccessLogEntry> entries = ClfLogParser.parseAll(lines);
        assertEquals(2, entries.size());
        assertEquals(LogFormat.COMMON, entries.get(0).format());
        assertEquals(LogFormat.COMBINED, entries.get(1).format());
        assertEquals("curl/8.5.0", entries.get(1).userAgent());
    }
}
