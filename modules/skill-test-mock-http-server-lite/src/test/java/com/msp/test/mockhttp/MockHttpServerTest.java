package com.msp.test.mockhttp;

import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class MockHttpServerTest {

    @Test
    void stubsJsonResponseAndRecordsJournal() throws Exception {
        try (MockHttpServer server = MockHttpServer.start()) {
            server.when("GET", "/api/health").respondJson(200, "{\"status\":\"UP\"}");

            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> resp = client.send(
                    HttpRequest.newBuilder(server.uri("/api/health")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(200, resp.statusCode());
            assertEquals("{\"status\":\"UP\"}", resp.body());
            assertEquals("application/json", resp.headers().firstValue("Content-Type").orElse(""));
            assertEquals(1, server.countRequests("GET", "/api/health"));
        }
    }

    @Test
    void returns404ForUnstubbedRoute() throws Exception {
        try (MockHttpServer server = MockHttpServer.start()) {
            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> resp = client.send(
                    HttpRequest.newBuilder(server.uri("/unknown")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(404, resp.statusCode());
            assertTrue(resp.body().contains("No stub"));
        }
    }

    @Test
    void recordsPostBodyAndCustomHeaders() throws Exception {
        try (MockHttpServer server = MockHttpServer.start()) {
            server.when("POST", "/orders").header("X-Trace", "t1").respond(201, "created");

            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> resp = client.send(
                    HttpRequest.newBuilder(server.uri("/orders?dryRun=true"))
                            .header("X-Client", "demo")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"item\":\"book\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(201, resp.statusCode());
            assertEquals("t1", resp.headers().firstValue("X-Trace").orElse(""));
            MockHttpServer.RecordedRequest rec = server.recordedRequests().get(0);
            assertEquals("POST", rec.method());
            assertEquals("/orders", rec.path());
            assertEquals("dryRun=true", rec.query());
            assertEquals("{\"item\":\"book\"}", rec.body());
        }
    }

    @Test
    void injectsFixedLatencyDelay() throws Exception {
        try (MockHttpServer server = MockHttpServer.start()) {
            server.when("GET", "/slow").delay(Duration.ofMillis(40)).respond(200, "done");

            HttpClient client = HttpClient.newHttpClient();
            long start = System.nanoTime();
            HttpResponse<String> resp = client.send(
                    HttpRequest.newBuilder(server.uri("/slow")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            long elapsedMs = Duration.ofNanos(System.nanoTime() - start).toMillis();

            assertEquals(200, resp.statusCode());
            assertTrue(elapsedMs >= 30, "Expected delay >= 30ms, got " + elapsedMs);
        }
    }

    @Test
    void resetClearsStubsAndJournal() throws Exception {
        try (MockHttpServer server = MockHttpServer.start()) {
            server.when("GET", "/ping").respond(200, "pong");
            HttpClient client = HttpClient.newHttpClient();
            assertEquals(200, client.send(
                    HttpRequest.newBuilder(server.uri("/ping")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());

            server.reset();
            assertTrue(server.recordedRequests().isEmpty());
            assertEquals(404, client.send(
                    HttpRequest.newBuilder(server.uri("/ping")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }
}
