package com.msp.test.mockjwks;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Pure JDK loopback mock OAuth/OIDC JWKS HTTP server (binds 127.0.0.1:0, AutoCloseable).
 */
public final class MockOauthJwksServer implements AutoCloseable {

    private final HttpServer server;
    private final AtomicReference<String> jwksJson;

    private MockOauthJwksServer(HttpServer server, String initialJwksJson) {
        this.server = server;
        this.jwksJson = new AtomicReference<>(initialJwksJson);
    }

    public static MockOauthJwksServer start(String initialJwksJson) throws IOException {
        Objects.requireNonNull(initialJwksJson, "initialJwksJson must not be null");
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        MockOauthJwksServer mock = new MockOauthJwksServer(srv, initialJwksJson);
        srv.createContext("/.well-known/jwks.json", exchange -> {
            byte[] body = mock.jwksJson.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        srv.start();
        return mock;
    }

    public void updateJwks(String newJwksJson) {
        jwksJson.set(Objects.requireNonNull(newJwksJson, "newJwksJson must not be null"));
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String jwksUrl() {
        return "http://127.0.0.1:" + port() + "/.well-known/jwks.json";
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
