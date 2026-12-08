package com.msp.text.logfmt;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LogfmtCodecTest {

    @Test
    void parsesStandardLogfmtPreservingInsertionOrder() {
        String line = "level=info msg=\"hello world\" latency_ms=12 service=auth-api";
        Map<String, String> parsed = LogfmtCodec.parse(line);

        assertEquals(List.of("level", "msg", "latency_ms", "service"), new ArrayList<>(parsed.keySet()));
        assertEquals("info", parsed.get("level"));
        assertEquals("hello world", parsed.get("msg"));
        assertEquals("12", parsed.get("latency_ms"));
        assertEquals("auth-api", parsed.get("service"));
    }

    @Test
    void handlesEscapedCharactersQuotesAndRoundTrip() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("level", "error");
        fields.put("msg", "failed \"connect\"\nretry\tpath=C:\\temp\\a");
        fields.put("code", 503);
        fields.put("empty", "");

        String encoded = LogfmtCodec.format(fields);
        assertEquals("level=error msg=\"failed \\\"connect\\\"\\nretry\\tpath=C:\\\\temp\\\\a\" code=503 empty=", encoded);

        Map<String, String> decoded = LogfmtCodec.parse(encoded);
        assertEquals("error", decoded.get("level"));
        assertEquals("failed \"connect\"\nretry\tpath=C:\\temp\\a", decoded.get("msg"));
        assertEquals("503", decoded.get("code"));
        assertEquals("", decoded.get("empty"));
        assertEquals(List.of("level", "msg", "code", "empty"), new ArrayList<>(decoded.keySet()));
    }

    @Test
    void supportsBareFlagsEmptyValuesAndWhitespaceOnlyLines() {
        Map<String, String> parsed = LogfmtCodec.parse("  debug   err=   retries=3  ");
        assertEquals("true", parsed.get("debug"));
        assertEquals("", parsed.get("err"));
        assertEquals("3", parsed.get("retries"));

        assertTrue(LogfmtCodec.parse("").isEmpty());
        assertTrue(LogfmtCodec.parse("   \t  ").isEmpty());
    }

    @Test
    void formatsSingleEntryAndNullValues() {
        assertEquals("msg=\"a=b c\"", LogfmtCodec.formatEntry("msg", "a=b c"));
        assertEquals("trace_id=", LogfmtCodec.formatEntry("trace_id", null));
        assertEquals("latency=42", LogfmtCodec.formatEntry("latency", 42));
    }

    @Test
    void throwsLogfmtParseExceptionOnMalformedInputs() {
        assertThrows(LogfmtParseException.class, () -> LogfmtCodec.parse("msg=\"unterminated"));
        assertThrows(LogfmtParseException.class, () -> LogfmtCodec.parse("msg=\"bad\\xescape\""));
        assertThrows(LogfmtParseException.class, () -> LogfmtCodec.parse("msg=\"hello\"trailing"));
        assertThrows(LogfmtParseException.class, () -> LogfmtCodec.parse("=noname"));
        assertThrows(LogfmtParseException.class, () -> LogfmtCodec.parse("k=a=b"));
    }

    @Test
    void rejectsInvalidKeysAndNullArguments() {
        assertThrows(IllegalArgumentException.class, () -> LogfmtCodec.parse(null));
        assertThrows(IllegalArgumentException.class, () -> LogfmtCodec.format(null));
        assertThrows(IllegalArgumentException.class, () -> LogfmtCodec.formatEntry("", "v"));
        assertThrows(IllegalArgumentException.class, () -> LogfmtCodec.formatEntry("bad key", "v"));
        assertThrows(IllegalArgumentException.class, () -> LogfmtCodec.formatEntry("bad=key", "v"));
    }
}
