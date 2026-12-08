package com.msp.msg.cloudevents;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CloudEventCodecTest {

    @Test
    void structuredJsonRoundTripWithJsonPayloadAndExtensions() {
        Instant now = Instant.parse("2026-06-15T10:30:00Z");
        CloudEvent original = CloudEvent.builder()
                .id("evt-1001")
                .source("/orders/service")
                .type("com.acme.order.created")
                .datacontenttype("application/json")
                .subject("order-42")
                .time(now)
                .extension("traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")
                .extension("tenantid", "acme-kr")
                .data("{\"orderId\":\"order-42\",\"amount\":15000}")
                .build();

        String json = CloudEventCodec.toJson(original);
        assertTrue(json.contains("\"specversion\":\"1.0\""));
        assertTrue(json.contains("\"data\":{\"orderId\":\"order-42\",\"amount\":15000}"));

        CloudEvent decoded = CloudEventCodec.fromJson(json);
        assertEquals(original, decoded);
    }

    @Test
    void structuredJsonRoundTripWithEscapedTextPayload() {
        CloudEvent original = CloudEvent.builder()
                .id("evt-text-2")
                .source(URI.create("urn:msp:notifier"))
                .type("com.acme.alert.sent")
                .datacontenttype("text/plain")
                .data("Line1\nLine2\t\"quoted\" \\ backslash")
                .build();

        String json = CloudEventCodec.toJson(original);
        CloudEvent decoded = CloudEventCodec.fromJson(json);

        assertEquals(original.data(), decoded.data());
        assertEquals("text/plain", decoded.datacontenttype());
        assertNull(decoded.time());
        assertTrue(decoded.extensions().isEmpty());
    }

    @Test
    void binaryModeHttpHeadersRoundTripCaseInsensitive() {
        Instant ts = Instant.parse("2026-06-15T11:00:00Z");
        CloudEvent original = CloudEvent.builder()
                .id("evt-bin-99")
                .source("https://api.example.com/payments")
                .type("com.acme.payment.captured")
                .datacontenttype("application/json")
                .subject("pay-99")
                .time(ts)
                .extension("region", "ap-northeast-2")
                .data("{\"status\":\"CAPTURED\"}")
                .build();

        Map<String, String> headers = CloudEventCodec.toBinaryHeaders(original);
        assertEquals("1.0", headers.get("ce-specversion"));
        assertEquals("evt-bin-99", headers.get("ce-id"));
        assertEquals("application/json", headers.get("Content-Type"));
        assertEquals("ap-northeast-2", headers.get("ce-region"));

        // Simulate case-insensitive HTTP proxy headers
        Map<String, String> mixedCaseHeaders = new LinkedHashMap<>();
        mixedCaseHeaders.put("CE-SpecVersion", "1.0");
        mixedCaseHeaders.put("CE-ID", "evt-bin-99");
        mixedCaseHeaders.put("Ce-Source", "https://api.example.com/payments");
        mixedCaseHeaders.put("ce-TYPE", "com.acme.payment.captured");
        mixedCaseHeaders.put("content-type", "application/json");
        mixedCaseHeaders.put("Ce-Subject", "pay-99");
        mixedCaseHeaders.put("CE-Time", "2026-06-15T11:00:00Z");
        mixedCaseHeaders.put("CE-Region", "ap-northeast-2");
        mixedCaseHeaders.put("X-Request-Id", "ignored-non-ce-header");

        CloudEvent decoded = CloudEventCodec.fromBinaryHeaders(mixedCaseHeaders, "{\"status\":\"CAPTURED\"}");
        assertEquals(original, decoded);
    }

    @Test
    void rejectsInvalidSpecVersionAndInvalidExtensionNames() {
        assertThrows(IllegalArgumentException.class, () -> CloudEvent.builder()
                .id("1")
                .source("/src")
                .specversion("0.3")
                .type("t")
                .build());

        assertThrows(IllegalArgumentException.class, () -> CloudEvent.builder()
                .id("1")
                .source("/src")
                .type("t")
                .extension("Bad-Name", "val")
                .build());

        assertThrows(IllegalArgumentException.class, () -> CloudEvent.builder()
                .id("1")
                .source("/src")
                .type("t")
                .extension("id", "collision")
                .build());
    }

    @Test
    void rejectsMissingRequiredAttributesInJsonAndHeaders() {
        String missingTypeJson = "{\"specversion\":\"1.0\",\"id\":\"1\",\"source\":\"/src\"}";
        assertThrows(IllegalArgumentException.class, () -> CloudEventCodec.fromJson(missingTypeJson));

        Map<String, String> missingSourceHeaders = Map.of(
                "ce-specversion", "1.0",
                "ce-id", "1",
                "ce-type", "com.acme.test"
        );
        assertThrows(IllegalArgumentException.class,
                () -> CloudEventCodec.fromBinaryHeaders(missingSourceHeaders, null));
    }

    @Test
    void rejectsMalformedJsonAndInvalidTimestamp() {
        assertThrows(IllegalArgumentException.class, () -> CloudEventCodec.fromJson("{not-valid-json"));
        assertThrows(IllegalArgumentException.class, () -> CloudEventCodec.fromJson("   "));

        String badTimeJson = "{\"specversion\":\"1.0\",\"id\":\"1\",\"source\":\"/s\",\"type\":\"t\",\"time\":\"not-a-date\"}";
        assertThrows(IllegalArgumentException.class, () -> CloudEventCodec.fromJson(badTimeJson));
    }
}
