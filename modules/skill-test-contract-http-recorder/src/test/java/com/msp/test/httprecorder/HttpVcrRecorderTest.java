package com.msp.test.httprecorder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class HttpVcrRecorderTest {

    @Test
    void recordsAndReplaysDeterministically() {
        AtomicInteger calls = new AtomicInteger();
        HttpVcrRecorder recorder = HttpVcrRecorder.recorder(req -> {
            calls.incrementAndGet();
            return new HttpVcrRecorder.HttpExchangeResponse(
                    200, Map.of("Content-Type", "application/json"), "{\"ok\":true}");
        });

        HttpVcrRecorder.HttpExchangeRequest req = HttpVcrRecorder.HttpExchangeRequest.of("GET", "/api/users/1");
        HttpVcrRecorder.HttpExchangeResponse live = recorder.execute(req);
        assertEquals(200, live.statusCode());
        assertEquals(1, calls.get());

        HttpVcrRecorder replayer = HttpVcrRecorder.replayer(recorder.interactions());
        HttpVcrRecorder.HttpExchangeResponse replayed = replayer.execute(req);
        assertEquals(200, replayed.statusCode());
        assertEquals("{\"ok\":true}", replayed.body());
        assertEquals("application/json", replayed.headers().get("Content-Type"));
    }

    @Test
    void autoModeHitsUpstreamOnceThenReplays() {
        AtomicInteger calls = new AtomicInteger();
        HttpVcrRecorder auto = HttpVcrRecorder.auto(req -> {
            int n = calls.incrementAndGet();
            return HttpVcrRecorder.HttpExchangeResponse.of(201, "created-" + n);
        });

        HttpVcrRecorder.HttpExchangeRequest req = HttpVcrRecorder.HttpExchangeRequest.of("POST", "/orders", "{\"qty\":2}");
        assertEquals("created-1", auto.execute(req).body());
        assertEquals("created-1", auto.execute(req).body());
        assertEquals(1, calls.get());
    }

    @Test
    void distinguishesRequestsByBody() {
        HttpVcrRecorder recorder = HttpVcrRecorder.recorder(req ->
                HttpVcrRecorder.HttpExchangeResponse.of(200, "echo:" + req.body()));
        recorder.execute(HttpVcrRecorder.HttpExchangeRequest.of("POST", "/echo", "alpha"));
        recorder.execute(HttpVcrRecorder.HttpExchangeRequest.of("POST", "/echo", "beta"));

        HttpVcrRecorder replayer = HttpVcrRecorder.replayer(recorder.interactions());
        assertEquals("echo:alpha", replayer.execute(HttpVcrRecorder.HttpExchangeRequest.of("POST", "/echo", "alpha")).body());
        assertEquals("echo:beta", replayer.execute(HttpVcrRecorder.HttpExchangeRequest.of("POST", "/echo", "beta")).body());
    }

    @Test
    void throwsWhenReplayMissing() {
        HttpVcrRecorder replayer = HttpVcrRecorder.replayer(List.of());
        assertThrows(IllegalStateException.class, () ->
                replayer.execute(HttpVcrRecorder.HttpExchangeRequest.of("GET", "/missing")));
    }

    @Test
    void persistsAndReloadsJsonCassette(@TempDir Path tempDir) throws Exception {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("X-Request-Id", "req-123");

        HttpVcrRecorder recorder = HttpVcrRecorder.recorder(req ->
                new HttpVcrRecorder.HttpExchangeResponse(200, headers, "{\"msg\":\"hello\\nworld\"}"));
        recorder.execute(HttpVcrRecorder.HttpExchangeRequest.of("GET", "/v1/ping"));

        Path cassetteFile = tempDir.resolve("cassettes/ping.json");
        recorder.saveCassette(cassetteFile);

        List<HttpVcrRecorder.RecordedInteraction> loaded = HttpVcrRecorder.loadCassette(cassetteFile);
        assertEquals(1, loaded.size());
        assertEquals("GET", loaded.get(0).request().method());
        assertEquals("/v1/ping", loaded.get(0).request().uri());
        assertEquals("{\"msg\":\"hello\\nworld\"}", loaded.get(0).response().body());
        assertEquals("req-123", loaded.get(0).response().headers().get("X-Request-Id"));
    }
}
