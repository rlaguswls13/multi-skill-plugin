package com.msp.test.mockhttp;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Lightweight declarative in-memory mock HTTP server on loopback port 0 (Pure Java 21).
 */
public final class MockHttpServer implements AutoCloseable {

    public record RecordedRequest(String method, String path, String query,
                                  Map<String, String> headers, String body) {
    }

    public record StubResponse(int statusCode, Map<String, String> headers, String body, Duration delay) {
        public StubResponse {
            headers = headers == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(headers));
            body = body == null ? "" : body;
            delay = delay == null ? Duration.ZERO : delay;
        }
    }

    private record RouteRule(String method, String path, StubResponse response) {
    }

    private final HttpServer server;
    private final List<RouteRule> rules = new CopyOnWriteArrayList<>();
    private final List<RecordedRequest> journal = new CopyOnWriteArrayList<>();

    private MockHttpServer(HttpServer server) {
        this.server = server;
        this.server.createContext("/", this::handle);
        this.server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        this.server.start();
    }

    public static MockHttpServer start() throws IOException {
        HttpServer httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        return new MockHttpServer(httpServer);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public URI baseUri() {
        return URI.create("http://127.0.0.1:" + port());
    }

    public URI uri(String path) {
        String normalized = path.startsWith("/") ? path : "/" + path;
        return URI.create("http://127.0.0.1:" + port() + normalized);
    }

    public RouteBuilder when(String method, String path) {
        return new RouteBuilder(method, path);
    }

    public List<RecordedRequest> recordedRequests() {
        return List.copyOf(journal);
    }

    public long countRequests(String method, String path) {
        String m = method.toUpperCase(Locale.ROOT);
        return journal.stream().filter(r -> r.method().equals(m) && r.path().equals(path)).count();
    }

    public void reset() {
        rules.clear();
        journal.clear();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);
            URI reqUri = exchange.getRequestURI();
            String path = reqUri.getPath();
            String query = reqUri.getRawQuery() == null ? "" : reqUri.getRawQuery();
            String reqBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

            Map<String, String> reqHeaders = new LinkedHashMap<>();
            exchange.getRequestHeaders().forEach((k, v) -> {
                if (v != null && !v.isEmpty()) {
                    reqHeaders.put(k, String.join(",", v));
                }
            });
            journal.add(new RecordedRequest(method, path, query, Collections.unmodifiableMap(reqHeaders), reqBody));

            StubResponse matched = null;
            for (int i = rules.size() - 1; i >= 0; i--) {
                RouteRule rule = rules.get(i);
                if (rule.method().equals(method) && rule.path().equals(path)) {
                    matched = rule.response();
                    break;
                }
            }

            if (matched == null) {
                byte[] notFound = ("No stub for " + method + " " + path).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, notFound.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(notFound);
                }
                return;
            }

            if (!matched.delay().isZero() && !matched.delay().isNegative()) {
                try {
                    Thread.sleep(matched.delay().toMillis());
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }

            for (Map.Entry<String, String> h : matched.headers().entrySet()) {
                exchange.getResponseHeaders().add(h.getKey(), h.getValue());
            }
            byte[] payload = matched.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(matched.statusCode(), payload.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(payload);
            }
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }

    public final class RouteBuilder {
        private final String method;
        private final String path;
        private int statusCode = 200;
        private final Map<String, String> headers = new LinkedHashMap<>();
        private String body = "";
        private Duration delay = Duration.ZERO;

        private RouteBuilder(String method, String path) {
            this.method = Objects.requireNonNull(method, "method").toUpperCase(Locale.ROOT);
            this.path = Objects.requireNonNull(path, "path");
        }

        public RouteBuilder status(int statusCode) {
            this.statusCode = statusCode;
            return this;
        }

        public RouteBuilder header(String name, String value) {
            this.headers.put(name, value);
            return this;
        }

        public RouteBuilder delay(Duration delay) {
            this.delay = Objects.requireNonNull(delay, "delay");
            return this;
        }

        public MockHttpServer respond(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body == null ? "" : body;
            rules.add(new RouteRule(method, path, new StubResponse(this.statusCode, this.headers, this.body, this.delay)));
            return MockHttpServer.this;
        }

        public MockHttpServer respondJson(int statusCode, String jsonBody) {
            this.headers.put("Content-Type", "application/json");
            return respond(statusCode, jsonBody);
        }
    }
}
