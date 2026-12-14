package com.msp.http.jsonrpc2;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * JSON-RPC 2.0 Request / Notification / Success Response / Error Response envelope codec (Pure Java 21).
 */
public final class JsonRpc2Codec {

    public static final int PARSE_ERROR = -32700;
    public static final int INVALID_REQUEST = -32600;
    public static final int METHOD_NOT_FOUND = -32601;
    public static final int INVALID_PARAMS = -32602;
    public static final int INTERNAL_ERROR = -32603;

    public record RpcRequest(String id, String method, String paramsJson) {
        public RpcRequest {
            Objects.requireNonNull(method, "method");
            if (method.isBlank()) throw new IllegalArgumentException("method must not be blank");
        }

        public boolean isNotification() {
            return id == null;
        }
    }

    public record RpcError(int code, String message, String dataJson) {
        public RpcError {
            Objects.requireNonNull(message, "message");
        }
    }

    public record RpcResponse(String id, String resultJson, RpcError error) {
        public boolean isSuccess() {
            return error == null;
        }
    }

    private JsonRpc2Codec() {
    }

    public static String encodeRequest(RpcRequest req) {
        Objects.requireNonNull(req, "req");
        StringBuilder sb = new StringBuilder("{\"jsonrpc\":\"2.0\",\"method\":");
        sb.append(quote(req.method()));
        if (req.paramsJson() != null && !req.paramsJson().isBlank()) {
            sb.append(",\"params\":").append(req.paramsJson().trim());
        }
        if (req.id() != null) {
            sb.append(",\"id\":").append(quote(req.id()));
        }
        return sb.append("}").toString();
    }

    public static String encodeSuccessResponse(String id, String resultJson) {
        Objects.requireNonNull(resultJson, "resultJson");
        return "{\"jsonrpc\":\"2.0\",\"result\":" + resultJson.trim()
                + ",\"id\":" + (id == null ? "null" : quote(id)) + "}";
    }

    public static String encodeErrorResponse(String id, RpcError error) {
        Objects.requireNonNull(error, "error");
        StringBuilder sb = new StringBuilder("{\"jsonrpc\":\"2.0\",\"error\":{\"code\":");
        sb.append(error.code()).append(",\"message\":").append(quote(error.message()));
        if (error.dataJson() != null && !error.dataJson().isBlank()) {
            sb.append(",\"data\":").append(error.dataJson().trim());
        }
        sb.append("},\"id\":").append(id == null ? "null" : quote(id)).append("}");
        return sb.toString();
    }

    public static RpcRequest parseRequest(String json) {
        Objects.requireNonNull(json, "json");
        if (!json.contains("\"jsonrpc\"") || !json.contains("\"2.0\"")) {
            throw new IllegalArgumentException("Missing jsonrpc 2.0 version field");
        }
        String method = extractStringField(json, "method");
        if (method == null || method.isBlank()) {
            throw new IllegalArgumentException("Missing JSON-RPC method");
        }
        String id = extractStringOrNumberField(json, "id");
        String params = extractRawField(json, "params");
        return new RpcRequest(id, method, params);
    }

    private static String extractStringField(String json, String field) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(json);
        return m.find() ? unescape(m.group(1)) : null;
    }

    private static String extractStringOrNumberField(String json, String field) {
        String s = extractStringField(json, field);
        if (s != null) return s;
        Matcher m = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*(-?\\d+)").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static String extractRawField(String json, String field) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*").matcher(json);
        if (!m.find()) return null;
        int start = m.end();
        if (start >= json.length()) return null;
        char first = json.charAt(start);
        if (first == '{' || first == '[') {
            char close = first == '{' ? '}' : ']';
            int depth = 0;
            boolean inStr = false;
            for (int i = start; i < json.length(); i++) {
                char c = json.charAt(i);
                if (c == '"' && (i == 0 || json.charAt(i - 1) != '\\')) inStr = !inStr;
                if (!inStr) {
                    if (c == first) depth++;
                    else if (c == close) {
                        depth--;
                        if (depth == 0) return json.substring(start, i + 1);
                    }
                }
            }
        }
        return null;
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\").replace("\\n", "\n").replace("\\r", "\r");
    }
}
