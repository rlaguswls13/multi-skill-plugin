package com.msp.fmt.jsonbombguard;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonBombGuardTest {

    @Test
    @SuppressWarnings("unchecked")
    void allowsValidJsonWithinLimitsAndReportsAccurateMetrics() {
        String json = "{\"user\":{\"name\":\"alice\",\"roles\":[\"ADMIN\",\"OPS\"]},\"active\":true}";
        GuardReport report = JsonBombGuard.inspect(json, BombGuardPolicy.defaults());

        assertTrue(report.safe());
        assertTrue(report.violations().isEmpty());
        assertEquals(3, report.maxObservedDepth());
        assertEquals(4, report.totalKeys());
        assertEquals(6, report.maxObservedStringLength()); // "active" = 6 chars
        assertEquals(2, report.maxObservedArrayLength());

        Map<String, Object> parsed = (Map<String, Object>) JsonBombGuard.guardAndParse(json, BombGuardPolicy.defaults());
        assertEquals(Boolean.TRUE, parsed.get("active"));
        assertEquals(List.of("ADMIN", "OPS"), ((Map<String, Object>) parsed.get("user")).get("roles"));
    }

    @Test
    void blocksDeeplyNestedJsonBombWithoutStackOverflow() {
        String bomb = "[".repeat(10_000) + "]".repeat(10_000);
        BombGuardPolicy policy = BombGuardPolicy.builder().maxDepth(32).build();

        GuardReport report = JsonBombGuard.inspect(bomb, policy);
        assertFalse(report.safe());
        assertEquals(ViolationType.MAX_DEPTH_EXCEEDED, report.violations().get(0).type());
        assertEquals(33, report.violations().get(0).observed());
        assertEquals(32, report.violations().get(0).limit());
    }

    @Test
    void blocksExcessiveTotalKeysAcrossNestedObjects() {
        String json = "{\"a\":{\"k1\":1,\"k2\":2},\"b\":{\"k3\":3,\"k4\":4}}";
        BombGuardPolicy policy = BombGuardPolicy.builder().maxTotalKeys(5).build();

        GuardReport report = JsonBombGuard.inspect(json, policy);
        assertFalse(report.safe());
        assertEquals(ViolationType.MAX_TOTAL_KEYS_EXCEEDED, report.violations().get(0).type());
        assertEquals(6, report.violations().get(0).observed());
    }

    @Test
    void blocksOversizedStringInBothKeyAndValue() {
        BombGuardPolicy policy = BombGuardPolicy.builder().maxStringLength(8).build();

        GuardReport longVal = JsonBombGuard.inspect("{\"msg\":\"123456789\"}", policy);
        assertFalse(longVal.safe());
        assertEquals(ViolationType.MAX_STRING_LENGTH_EXCEEDED, longVal.violations().get(0).type());

        GuardReport longKey = JsonBombGuard.inspect("{\"long_key_name\":1}", policy);
        assertFalse(longKey.safe());
        assertEquals(ViolationType.MAX_STRING_LENGTH_EXCEEDED, longKey.violations().get(0).type());
    }

    @Test
    void blocksOversizedArrayLength() {
        String json = "{\"items\":[1,2,3,4,5,6]}";
        BombGuardPolicy policy = BombGuardPolicy.builder().maxArrayLength(5).build();

        GuardReport report = JsonBombGuard.inspect(json, policy);
        assertFalse(report.safe());
        assertEquals(ViolationType.MAX_ARRAY_LENGTH_EXCEEDED, report.violations().get(0).type());
        assertEquals(6, report.violations().get(0).observed());
    }

    @Test
    void blocksOversizedInputBytesBeforeDecodingUtf8() {
        String multiByteJson = "{\"k\":\"한글테스트\"}"; // UTF-8 > char length
        byte[] bytes = multiByteJson.getBytes(StandardCharsets.UTF_8);
        BombGuardPolicy policy = BombGuardPolicy.builder().maxInputBytes(bytes.length - 1).build();

        GuardReport fromBytes = JsonBombGuard.inspect(bytes, policy);
        assertFalse(fromBytes.safe());
        assertEquals(ViolationType.MAX_INPUT_BYTES_EXCEEDED, fromBytes.violations().get(0).type());

        GuardReport fromString = JsonBombGuard.inspect(multiByteJson, policy);
        assertFalse(fromString.safe());
        assertEquals(ViolationType.MAX_INPUT_BYTES_EXCEEDED, fromString.violations().get(0).type());
    }

    @Test
    void guardAndParseThrowsExceptionWithReportOnViolationAndMalformedJson() {
        BombGuardPolicy strict = BombGuardPolicy.builder().maxDepth(2).build();
        JsonBombViolationException depthEx = assertThrows(
                JsonBombViolationException.class,
                () -> JsonBombGuard.guardAndParse("{\"a\":{\"b\":{\"c\":1}}}", strict));
        assertEquals(ViolationType.MAX_DEPTH_EXCEEDED, depthEx.primaryViolation());
        assertFalse(depthEx.report().safe());

        JsonBombViolationException syntaxEx = assertThrows(
                JsonBombViolationException.class,
                () -> JsonBombGuard.guardAndParse("{\"a\": [1, 2, ]}", BombGuardPolicy.defaults()));
        assertEquals(ViolationType.MALFORMED_JSON, syntaxEx.primaryViolation());
    }
}
