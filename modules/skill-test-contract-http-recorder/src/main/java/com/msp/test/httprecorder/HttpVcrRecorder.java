package com.msp.test.httprecorder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * HTTP VCR cassette recorder and deterministic replayer (Pure Java 21, zero runtime dependencies).
 */
public final class HttpVcrRecorder {

    public enum Mode {
        RECORD,
        REPLAY,
        AUTO
    }

    public record HttpExchangeRequest(String method, String uri, Map<String, String> headers, String body) {
        public HttpExchangeRequest {
            Objects.requireNonNull(method, "method");
            Objects.requireNonNull(uri, "uri");
            method = method.toUpperCase(Locale.ROOT);
            headers = headers == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(headers));
            body = body == null ? "" : body;
        }

        public static HttpExchangeRequest of(String method, String uri) {
            return new HttpExchangeRequest(method, uri, Map.of(), "");
        }

        public static HttpExchangeRequest of(String method, String uri, String body) {
            return new HttpExchangeRequest(method, uri, Map.of(), body);
        }
    }

    public record HttpExchangeResponse(int statusCode, Map<String, String> headers, String body) {
        public HttpExchangeResponse {
            headers = headers == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(headers));
            body = body == null ? "" : body;
        }

        public static HttpExchangeResponse of(int statusCode, String body) {
            return new HttpExchangeResponse(statusCode, Map.of(), body);
        }
    }

    public record RecordedInteraction(HttpExchangeRequest request, HttpExchangeResponse response) {
        public RecordedInteraction {
            Objects.requireNonNull(request, "request");
            Objects.requireNonNull(response, "response");
        }
    }

    private final Mode mode;
    private final List<RecordedInteraction> interactions = new ArrayList<>();
    private final Function<HttpExchangeRequest, HttpExchangeResponse> upstream;

    public HttpVcrRecorder(Mode mode, Function<HttpExchangeRequest, HttpExchangeResponse> upstream) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.upstream = upstream;
    }

    public static HttpVcrRecorder recorder(Function<HttpExchangeRequest, HttpExchangeResponse> upstream) {
        return new HttpVcrRecorder(Mode.RECORD, Objects.requireNonNull(upstream, "upstream"));
    }

    public static HttpVcrRecorder replayer(List<RecordedInteraction> cassette) {
        HttpVcrRecorder r = new HttpVcrRecorder(Mode.REPLAY, null);
        if (cassette != null) {
            r.interactions.addAll(cassette);
        }
        return r;
    }

    public static HttpVcrRecorder auto(Function<HttpExchangeRequest, HttpExchangeResponse> upstream) {
        return new HttpVcrRecorder(Mode.AUTO, Objects.requireNonNull(upstream, "upstream"));
    }

    public synchronized HttpExchangeResponse execute(HttpExchangeRequest request) {
        Objects.requireNonNull(request, "request");
        if (mode == Mode.REPLAY) {
            return findMatch(request).map(RecordedInteraction::response)
                    .orElseThrow(() -> new IllegalStateException(
                            "No recorded VCR interaction for " + request.method() + " " + request.uri()));
        }
        if (mode == Mode.AUTO) {
            Optional<RecordedInteraction> existing = findMatch(request);
            if (existing.isPresent()) {
                return existing.get().response();
            }
        }
        if (upstream == null) {
            throw new IllegalStateException("Upstream transport is required in mode " + mode);
        }
        HttpExchangeResponse response = Objects.requireNonNull(upstream.apply(request), "upstream response");
        interactions.add(new RecordedInteraction(request, response));
        return response;
    }

    private Optional<RecordedInteraction> findMatch(HttpExchangeRequest request) {
        for (RecordedInteraction item : interactions) {
            HttpExchangeRequest r = item.request();
            if (r.method().equals(request.method())
                    && r.uri().equals(request.uri())
                    && r.body().equals(request.body())) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    public synchronized List<RecordedInteraction> interactions() {
        return List.copyOf(interactions);
    }

    public synchronized String toJsonCassette() {
        StringBuilder sb = new StringBuilder();
        sb.append("[\n");
        for (int i = 0; i < interactions.size(); i++) {
            RecordedInteraction item = interactions.get(i);
            sb.append("  {\n");
            sb.append("    \"method\": ").append(jsonStr(item.request().method())).append(",\n");
            sb.append("    \"uri\": ").append(jsonStr(item.request().uri())).append(",\n");
            sb.append("    \"requestBody\": ").append(jsonStr(item.request().body())).append(",\n");
            sb.append("    \"statusCode\": ").append(item.response().statusCode()).append(",\n");
            sb.append("    \"responseBody\": ").append(jsonStr(item.response().body())).append(",\n");
            sb.append("    \"responseHeaders\": ").append(jsonMap(item.response().headers())).append("\n");
            sb.append("  }").append(i + 1 < interactions.size() ? ",\n" : "\n");
        }
        sb.append("]");
        return sb.toString();
    }

    public synchronized void saveCassette(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Files.writeString(path, toJsonCassette(), StandardCharsets.UTF_8);
    }

    public static List<RecordedInteraction> loadCassette(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        return parseJsonCassette(Files.readString(path, StandardCharsets.UTF_8));
    }

    public static List<RecordedInteraction> parseJsonCassette(String json) {
        Objects.requireNonNull(json, "json");
        MiniJsonParser p = new MiniJsonParser(json);
        List<Object> arr = p.parseArray();
        List<RecordedInteraction> result = new ArrayList<>();
        for (Object elem : arr) {
            @SuppressWarnings("unchecked")
            Map<String, Object> obj = (Map<String, Object>) elem;
            String method = (String) obj.get("method");
            String uri = (String) obj.get("uri");
            String reqBody = (String) obj.getOrDefault("requestBody", "");
            int statusCode = ((Number) obj.get("statusCode")).intValue();
            String respBody = (String) obj.getOrDefault("responseBody", "");
            Map<String, String> headers = new LinkedHashMap<>();
            Object rawHeaders = obj.get("responseHeaders");
            if (rawHeaders instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    headers.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
                }
            }
            result.add(new RecordedInteraction(
                    new HttpExchangeRequest(method, uri, Map.of(), reqBody),
                    new HttpExchangeResponse(statusCode, headers, respBody)
            ));
        }
        return result;
    }

    private static String jsonMap(Map<String, String> map) {
        StringBuilder sb = new StringBuilder("{");
        int idx = 0;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (idx++ > 0) sb.append(", ");
            sb.append(jsonStr(e.getKey())).append(": ").append(jsonStr(e.getValue()));
        }
        return sb.append("}").toString();
    }

    private static String jsonStr(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append("\"").toString();
    }

    private static final class MiniJsonParser {
        private final String s;
        private int pos;

        MiniJsonParser(String s) {
            this.s = s;
        }

        List<Object> parseArray() {
            skipWs();
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWs();
            if (peek() == ']') {
                pos++;
                return list;
            }
            while (true) {
                skipWs();
                list.add(parseValue());
                skipWs();
                char c = peek();
                if (c == ',') {
                    pos++;
                } else if (c == ']') {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Unexpected char in array at " + pos + ": " + c);
                }
            }
            return list;
        }

        Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs();
            if (peek() == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                expect(':');
                skipWs();
                Object val = parseValue();
                map.put(key, val);
                skipWs();
                char c = peek();
                if (c == ',') {
                    pos++;
                } else if (c == '}') {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Unexpected char in object at " + pos + ": " + c);
                }
            }
            return map;
        }

        Object parseValue() {
            skipWs();
            char c = peek();
            if (c == '"') return parseString();
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '-' || Character.isDigit(c)) return parseNumber();
            if (s.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (s.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            if (s.startsWith("null", pos)) { pos += 4; return null; }
            throw new IllegalArgumentException("Unexpected token at " + pos);
        }

        String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    char esc = s.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            String hex = s.substring(pos, pos + 4);
                            pos += 4;
                            sb.append((char) Integer.parseInt(hex, 16));
                        }
                        default -> sb.append(esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        Integer parseNumber() {
            int start = pos;
            if (peek() == '-') pos++;
            while (pos < s.length() && Character.isDigit(s.charAt(pos))) pos++;
            return Integer.parseInt(s.substring(start, pos));
        }

        void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        char peek() {
            if (pos >= s.length()) throw new IllegalArgumentException("Unexpected EOF");
            return s.charAt(pos);
        }

        void expect(char expected) {
            if (peek() != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' at " + pos);
            }
            pos++;
        }
    }
}
