package com.msp.test.mockjwks;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockOauthJwksServerTest {

    @Test
    void servesJwksJsonOnEphemeralLoopbackPort() throws Exception {
        try (var srv = MockOauthJwksServer.start("{\"keys\":[{\"kid\":\"k1\"}]}")) {
            var client = HttpClient.newHttpClient();
            var req = HttpRequest.newBuilder(URI.create(srv.jwksUrl())).GET().build();
            var res = client.send(req, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, res.statusCode());
            assertTrue(res.body().contains("\"kid\":\"k1\""));
        }
    }

    @Test
    void supportsDynamicJwksKeyRotation() throws Exception {
        try (var srv = MockOauthJwksServer.start("{\"keys\":[{\"kid\":\"v1\"}]}")) {
            srv.updateJwks("{\"keys\":[{\"kid\":\"v2\"}]}");
            var client = HttpClient.newHttpClient();
            var res = client.send(HttpRequest.newBuilder(URI.create(srv.jwksUrl())).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(res.body().contains("\"kid\":\"v2\""));
        }
    }

    @Test
    void allocatesPositivePort() throws Exception {
        try (var srv = MockOauthJwksServer.start("{\"keys\":[]}")) {
            assertTrue(srv.port() > 0);
            assertTrue(srv.jwksUrl().startsWith("http://127.0.0.1:"));
        }
    }
}
