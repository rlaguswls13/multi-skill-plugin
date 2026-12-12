package com.msp.obs.otlp;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OtlpSpanJsonSerializerTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String ROOT_SPAN_ID = "00f067aa0ba902b7";
    private static final String CHILD_SPAN_ID = "b7ad6b7169203331";

    @Test
    void shouldSerializeStandardOtlpResourceSpansPayload() {
        OtlpSpan span = OtlpSpan.builder()
                .traceId(TRACE_ID)
                .spanId(ROOT_SPAN_ID)
                .name("GET /api/orders")
                .kind(OtlpSpanKind.SERVER)
                .startTimeUnixNano(1_700_000_000_000_000_000L)
                .endTimeUnixNano(1_700_000_000_050_000_000L)
                .attribute("http.method", "GET")
                .attribute("http.status_code", 200L)
                .attribute("http.retry", false)
                .attribute("sample.weight", 0.5)
                .status(OtlpStatus.ok())
                .build();

        String json = OtlpSpanJsonSerializer.serialize("checkout-service", List.of(span));

        assertTrue(json.startsWith("{\"resourceSpans\":[{\"resource\":{\"attributes\":[{\"key\":\"service.name\",\"value\":{\"stringValue\":\"checkout-service\"}}]}"));
        assertTrue(json.contains("\"traceId\":\"" + TRACE_ID + "\""));
        assertTrue(json.contains("\"spanId\":\"" + ROOT_SPAN_ID + "\""));
        assertFalse(json.contains("\"parentSpanId\""));
        assertTrue(json.contains("\"kind\":2"));
        assertTrue(json.contains("\"startTimeUnixNano\":\"1700000000000000000\""));
        assertTrue(json.contains("\"endTimeUnixNano\":\"1700000000050000000\""));
        assertTrue(json.contains("{\"key\":\"http.status_code\",\"value\":{\"intValue\":\"200\"}}"));
        assertTrue(json.contains("{\"key\":\"http.retry\",\"value\":{\"boolValue\":false}}"));
        assertTrue(json.contains("{\"key\":\"sample.weight\",\"value\":{\"doubleValue\":0.5}}"));
        assertTrue(json.contains("\"status\":{\"code\":1}"));
    }

    @Test
    void shouldIncludeParentSpanIdAndErrorStatusMessage() {
        OtlpSpan child = OtlpSpan.builder()
                .traceId(TRACE_ID.toUpperCase())
                .spanId(CHILD_SPAN_ID)
                .parentSpanId(ROOT_SPAN_ID)
                .name("postgres.query")
                .kind(OtlpSpanKind.CLIENT)
                .startTimeUnixNano(1_700_000_000_010_000_000L)
                .endTimeUnixNano(1_700_000_000_040_000_000L)
                .status(OtlpStatus.error("connection \"pool\" exhausted\nretry=3"))
                .build();

        String json = OtlpSpanJsonSerializer.serialize("checkout-service", List.of(child));

        assertTrue(json.contains("\"traceId\":\"" + TRACE_ID + "\""));
        assertTrue(json.contains("\"parentSpanId\":\"" + ROOT_SPAN_ID + "\""));
        assertTrue(json.contains("\"status\":{\"code\":2,\"message\":\"connection \\\"pool\\\" exhausted\\nretry=3\"}"));
    }

    @Test
    void shouldPreserveCustomResourceAttributesAndScopeMetadata() {
        OtlpResource resource = new OtlpResource("billing-api", List.of(
                OtlpAttribute.ofString("deployment.environment", "prod"),
                OtlpAttribute.ofLong("host.cpu.count", 8)
        ));

        String json = OtlpSpanJsonSerializer.serialize(resource, "com.acme.tracing", "1.4.0", List.of());

        assertTrue(json.contains("{\"key\":\"service.name\",\"value\":{\"stringValue\":\"billing-api\"}}"));
        assertTrue(json.contains("{\"key\":\"deployment.environment\",\"value\":{\"stringValue\":\"prod\"}}"));
        assertTrue(json.contains("{\"key\":\"host.cpu.count\",\"value\":{\"intValue\":\"8\"}}"));
        assertTrue(json.contains("\"scope\":{\"name\":\"com.acme.tracing\",\"version\":\"1.4.0\"}"));
        assertTrue(json.contains("\"spans\":[]"));
    }

    @Test
    void shouldEscapeControlCharactersAndBackslashesInJsonStrings() {
        OtlpSpan span = OtlpSpan.builder()
                .traceId(TRACE_ID)
                .spanId(ROOT_SPAN_ID)
                .name("op\\path\t\"quoted\"")
                .startTimeUnixNano(100L)
                .endTimeUnixNano(200L)
                .attribute("raw.ctrl", "a\u0007b")
                .build();

        String json = OtlpSpanJsonSerializer.serialize("svc", List.of(span));

        assertTrue(json.contains("\"name\":\"op\\\\path\\t\\\"quoted\\\"\""));
        assertTrue(json.contains("\"stringValue\":\"a\\u0007b\""));
    }

    @Test
    void shouldRejectInvalidHexIdsAndInvertedTimestamps() {
        assertThrows(IllegalArgumentException.class, () -> OtlpSpan.builder()
                .traceId("short")
                .spanId(ROOT_SPAN_ID)
                .name("op")
                .startTimeUnixNano(10)
                .endTimeUnixNano(20)
                .build());

        assertThrows(IllegalArgumentException.class, () -> OtlpSpan.builder()
                .traceId("00000000000000000000000000000000")
                .spanId(ROOT_SPAN_ID)
                .name("op")
                .startTimeUnixNano(10)
                .endTimeUnixNano(20)
                .build());

        assertThrows(IllegalArgumentException.class, () -> OtlpSpan.builder()
                .traceId(TRACE_ID)
                .spanId(ROOT_SPAN_ID)
                .name("op")
                .startTimeUnixNano(500)
                .endTimeUnixNano(400)
                .build());
    }

    @Test
    void shouldRejectNonFiniteDoubleAndUnsupportedAttributeTypes() {
        assertThrows(IllegalArgumentException.class, () -> OtlpAttribute.ofDouble("k", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new OtlpAttribute("k", new Object()));
    }
}
