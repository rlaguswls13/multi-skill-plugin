package com.msp.test.mockwebhook;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockWebhookReceiverTest {

    @Test
    void capturesPostedWebhookPayload() throws Exception {
        try (var srv = MockWebhookReceiver.start()) {
            var client = HttpClient.newHttpClient();
            var req = HttpRequest.newBuilder(URI.create(srv.webhookUrl()))
                    .POST(HttpRequest.BodyPublishers.ofString("{\"event\":\"paid\"}"))
                    .build();
            var res = client.send(req, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, res.statusCode());
            assertEquals(1, srv.requests().size());
            assertEquals("{\"event\":\"paid\"}", srv.requests().get(0).body());
        }
    }

    @Test
    void clearEmptiesCapturedRequests() throws Exception {
        try (var srv = MockWebhookReceiver.start()) {
            HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create(srv.webhookUrl()))
                            .POST(HttpRequest.BodyPublishers.ofString("x")).build(),
                    HttpResponse.BodyHandlers.discarding());
            srv.clear();
            assertTrue(srv.requests().isEmpty());
        }
    }

    @Test
    void startsCleanWithZeroRequests() throws Exception {
        try (var srv = MockWebhookReceiver.start()) {
            assertTrue(srv.requests().isEmpty());
            assertTrue(srv.webhookUrl().endsWith("/webhook"));
        }
    }
}
