package com.msp.obs.jsonlog;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StructuredJsonLogEncoderTest {

    private static final Instant FIXED_TS = Instant.parse("2026-12-13T10:15:30.123Z");

    @Test
    void shouldEncodeEcsSchemaWithMdcAndException() {
        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder(LogSchema.ECS);
        Map<String, String> mdc = new LinkedHashMap<>();
        mdc.put("traceId", "4bf92f3577b34da6a3ce929d0e0e4736");
        mdc.put("spanId", "00f067aa0ba902b7");
        mdc.put("tenant", "acme");

        IllegalStateException ex = new IllegalStateException("payment gateway timeout");
        ex.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.PayService", "charge", "PayService.java", 44)
        });

        LogRecord record = LogRecord.builder()
                .timestamp(FIXED_TS)
                .level(LogLevel.ERROR)
                .loggerName("com.acme.PayService")
                .threadName("vt-worker-1")
                .serviceName("billing-api")
                .message("Failed to charge card")
                .mdc(mdc)
                .throwable(ex)
                .build();

        String json = encoder.encode(record);
        assertTrue(json.startsWith("{\"@timestamp\":\"2026-12-13T10:15:30.123Z\",\"log.level\":\"ERROR\""));
        assertTrue(json.contains("\"log.logger\":\"com.acme.PayService\""));
        assertTrue(json.contains("\"process.thread.name\":\"vt-worker-1\""));
        assertTrue(json.contains("\"service.name\":\"billing-api\""));
        assertTrue(json.contains("\"trace.id\":\"4bf92f3577b34da6a3ce929d0e0e4736\""));
        assertTrue(json.contains("\"span.id\":\"00f067aa0ba902b7\""));
        assertTrue(json.contains("\"labels\":{\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\",\"spanId\":\"00f067aa0ba902b7\",\"tenant\":\"acme\"}"));
        assertTrue(json.contains("\"error.type\":\"java.lang.IllegalStateException\""));
        assertTrue(json.contains("\"error.message\":\"payment gateway timeout\""));
        assertTrue(json.contains("com.acme.PayService.charge(PayService.java:44)"));
        assertTrue(json.endsWith("}"));
    }

    @Test
    void shouldEncodeGcpCloudLoggingSchemaWithMappedSeverities() {
        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder(LogSchema.GCP_CLOUD_LOGGING);
        LogRecord warnRecord = LogRecord.builder()
                .timestamp(FIXED_TS)
                .level(LogLevel.WARN)
                .serviceName("edge-proxy")
                .message("Upstream slow")
                .mdc("region", "asia-northeast3")
                .build();

        String warnJson = encoder.encode(warnRecord);
        assertTrue(warnJson.contains("\"severity\":\"WARNING\""));
        assertTrue(warnJson.contains("\"logging.googleapis.com/labels\":{\"region\":\"asia-northeast3\"}"));

        LogRecord fatalRecord = LogRecord.builder()
                .timestamp(FIXED_TS)
                .level(LogLevel.FATAL)
                .message("OOM imminent")
                .build();
        assertTrue(encoder.encode(fatalRecord).contains("\"severity\":\"CRITICAL\""));
    }

    @Test
    void shouldEncodeDatadogSchemaWithTracePromotionAndErrorFields() {
        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder(LogSchema.DATADOG);
        RuntimeException root = new RuntimeException("db down");
        root.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.Repo", "save", "Repo.java", 19)
        });

        LogRecord record = LogRecord.builder()
                .timestamp(FIXED_TS)
                .level(LogLevel.ERROR)
                .serviceName("order-service")
                .loggerName("com.acme.OrderService")
                .threadName("http-1")
                .message("Order failed")
                .mdc("traceId", "1234567890")
                .mdc("spanId", "987654321")
                .throwable(root)
                .build();

        String json = encoder.encode(record);
        assertTrue(json.contains("\"status\":\"error\""));
        assertTrue(json.contains("\"dd.trace_id\":\"1234567890\""));
        assertTrue(json.contains("\"dd.span_id\":\"987654321\""));
        assertTrue(json.contains("\"error.kind\":\"java.lang.RuntimeException\""));
        assertTrue(json.contains("\"error.stack\":\"java.lang.RuntimeException: db down"));
    }

    @Test
    void shouldEscapeSpecialAndControlCharactersPerRfc8259() {
        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder(LogSchema.ECS);
        LogRecord record = LogRecord.builder()
                .timestamp(FIXED_TS)
                .level(LogLevel.INFO)
                .message("Quote \"hello\" \\ slash\nline2\tctrl:\u0007\u001f")
                .build();

        String json = encoder.encode(record);
        assertTrue(json.contains("\"message\":\"Quote \\\"hello\\\" \\\\ slash\\nline2\\tctrl:\\u0007\\u001f\""));
    }

    @Test
    void shouldReuseThreadLocalBufferAndTrimOversizedBuffers() {
        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder(LogSchema.ECS, 128, 512);
        String hugeMessage = "X".repeat(1024);

        String hugeJson = encoder.encode(LogRecord.builder()
                .timestamp(FIXED_TS)
                .level(LogLevel.INFO)
                .message(hugeMessage)
                .build());
        assertTrue(hugeJson.contains(hugeMessage));
        // Oversized buffer must have been reset back to initial capacity
        assertEquals(128, encoder.currentThreadBufferCapacity());

        // Zero-alloc encodeTo into caller-supplied StringBuilder
        StringBuilder target = new StringBuilder(256);
        encoder.encodeTo(LogRecord.builder()
                .timestamp(FIXED_TS)
                .level(LogLevel.DEBUG)
                .message("compact")
                .build(), target);
        assertEquals("{\"@timestamp\":\"2026-12-13T10:15:30.123Z\",\"log.level\":\"DEBUG\",\"message\":\"compact\"}",
                target.toString());
    }

    @Test
    void shouldValidateConstructorAndNullArguments() {
        assertThrows(NullPointerException.class, () -> new StructuredJsonLogEncoder(null));
        assertThrows(IllegalArgumentException.class, () -> new StructuredJsonLogEncoder(LogSchema.ECS, 0, 100));
        assertThrows(IllegalArgumentException.class, () -> new StructuredJsonLogEncoder(LogSchema.ECS, 512, 256));

        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder(LogSchema.ECS);
        assertThrows(NullPointerException.class, () -> encoder.encode(null));
        assertThrows(NullPointerException.class, () -> encoder.encodeTo(null, new StringBuilder()));
    }
}
