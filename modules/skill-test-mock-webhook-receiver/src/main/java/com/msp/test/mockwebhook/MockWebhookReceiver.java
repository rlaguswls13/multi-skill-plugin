package com.msp.test.mockwebhook;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pure JDK loopback mock webhook receiver capturing incoming HTTP requests (binds 127.0.0.1:0, AutoCloseable).
 */
public final class MockWebhookReceiver implements AutoCloseable {

    public record CapturedRequest(String method, String path, String body) {
    }

    private final HttpServer server;
    private final List<CapturedRequest> captured = new CopyOnWriteArrayList<>();

    private MockWebhookReceiver(HttpServer server) {
        this.server = server;
    }

    public static MockWebhookReceiver start() throws IOException {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        MockWebhookReceiver mock = new MockWebhookReceiver(srv);
        srv.createContext("/webhook", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            mock.captured.add(new CapturedRequest(exchange.getRequestMethod(), exchange.getRequestURI().getPath(), body));
            byte[] resp = "{\"received\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        srv.start();
        return mock;
    }

    public String webhookUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/webhook";
    }

    public List<CapturedRequest> requests() {
        return List.copyOf(captured);
    }

    public void clear() {
        captured.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
