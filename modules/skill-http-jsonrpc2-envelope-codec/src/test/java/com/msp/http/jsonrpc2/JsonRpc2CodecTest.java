package com.msp.http.jsonrpc2;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JsonRpc2CodecTest {

    @Test
    void encodesAndParsesStandardRequest() {
        var req = new JsonRpc2Codec.RpcRequest("req-1", "math.add", "[10,20]");
        String json = JsonRpc2Codec.encodeRequest(req);
        assertTrue(json.contains("\"jsonrpc\":\"2.0\""));
        assertTrue(json.contains("\"method\":\"math.add\""));

        JsonRpc2Codec.RpcRequest parsed = JsonRpc2Codec.parseRequest(json);
        assertEquals("req-1", parsed.id());
        assertEquals("math.add", parsed.method());
        assertEquals("[10,20]", parsed.paramsJson());
        assertFalse(parsed.isNotification());
    }

    @Test
    void encodesAndParsesNotificationWithoutId() {
        var notif = new JsonRpc2Codec.RpcRequest(null, "events.notify", "{\"ok\":true}");
        String json = JsonRpc2Codec.encodeRequest(notif);
        assertFalse(json.contains("\"id\""));

        JsonRpc2Codec.RpcRequest parsed = JsonRpc2Codec.parseRequest(json);
        assertTrue(parsed.isNotification());
        assertEquals("events.notify", parsed.method());
        assertEquals("{\"ok\":true}", parsed.paramsJson());
    }

    @Test
    void encodesSuccessResponse() {
        String json = JsonRpc2Codec.encodeSuccessResponse("42", "{\"sum\":30}");
        assertEquals("{\"jsonrpc\":\"2.0\",\"result\":{\"sum\":30},\"id\":\"42\"}", json);
    }

    @Test
    void encodesErrorResponseWithOptionalData() {
        var err = new JsonRpc2Codec.RpcError(JsonRpc2Codec.METHOD_NOT_FOUND, "Method not found", "{\"hint\":\"check name\"}");
        String json = JsonRpc2Codec.encodeErrorResponse("7", err);
        assertTrue(json.contains("\"code\":-32601"));
        assertTrue(json.contains("\"message\":\"Method not found\""));
        assertTrue(json.contains("\"data\":{\"hint\":\"check name\"}"));
    }

    @Test
    void rejectsInvalidJsonRpcVersionOrMissingMethod() {
        assertThrows(IllegalArgumentException.class, () ->
                JsonRpc2Codec.parseRequest("{\"jsonrpc\":\"1.0\",\"method\":\"a\"}"));
        assertThrows(IllegalArgumentException.class, () ->
                JsonRpc2Codec.parseRequest("{\"jsonrpc\":\"2.0\"}"));
    }
}
