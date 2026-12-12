package com.msp.obs.statsd;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StatsdCodecTest {

    @Test
    void shouldFormatAndParseCounterWithSampleRateAndTags() {
        StatsdMetric metric = StatsdMetric.counter(
                "http.requests.count", 5, 0.25, List.of("env:prod", "region:ap-northeast-2"));

        String packet = StatsdCodec.format(metric);
        assertEquals("http.requests.count:5|c|@0.25|#env:prod,region:ap-northeast-2", packet);

        StatsdMetric parsed = StatsdCodec.parse(packet);
        assertEquals(metric, parsed);
    }

    @Test
    void shouldSupportAllSixStatsdAndDogStatsdMetricTypes() {
        List<StatsdMetric> metrics = List.of(
                StatsdMetric.counter("req.count", 1L, List.of("svc:api")),
                StatsdMetric.gauge("jvm.heap.mb", 512.5, List.of("node:a")),
                StatsdMetric.timer("db.query.time", 42.75, 0.5, List.of("db:pg")),
                StatsdMetric.histogram("payload.bytes", 2048, null, List.of()),
                StatsdMetric.set("users.unique", "user-uuid-991", List.of("tier:pro")),
                StatsdMetric.distribution("checkout.latency", 135.2, 0.1, List.of("env:prod", "canary"))
        );

        String batch = StatsdCodec.formatBatch(metrics);
        List<StatsdMetric> parsed = StatsdCodec.parseBatch(batch);

        assertEquals(6, parsed.size());
        assertEquals(metrics, parsed);
        assertTrue(batch.contains("users.unique:user-uuid-991|s|#tier:pro"));
        assertTrue(batch.contains("checkout.latency:135.2|d|@0.1|#env:prod,canary"));
    }

    @Test
    void shouldSupportSignedGaugeDeltaValues() {
        StatsdMetric inc = StatsdMetric.gaugeDelta("connections.active", "+3", List.of("pool:main"));
        StatsdMetric dec = StatsdMetric.gaugeDelta("connections.active", "-1", List.of("pool:main"));

        assertEquals("connections.active:+3|g|#pool:main", StatsdCodec.format(inc));
        assertEquals("connections.active:-1|g|#pool:main", StatsdCodec.format(dec));
        assertEquals(inc, StatsdCodec.parse("connections.active:+3|g|#pool:main"));
    }

    @Test
    void shouldParseDogStatsdPacketWithReversedTagAndSampleRateSections() {
        StatsdMetric parsed = StatsdCodec.parse("cache.hits:12|c|#cache:redis,env:stage|@0.5");

        assertEquals("cache.hits", parsed.name());
        assertEquals("12", parsed.value());
        assertEquals(StatsdMetricType.COUNTER, parsed.type());
        assertEquals(0.5, parsed.sampleRate());
        assertEquals(List.of("cache:redis", "env:stage"), parsed.tags());
    }

    @Test
    void shouldRejectInvalidPacketsAndIllegalSampleRates() {
        assertThrows(IllegalArgumentException.class, () -> StatsdCodec.parse("invalid_without_pipe"));
        assertThrows(IllegalArgumentException.class, () -> StatsdCodec.parse("metric:10|unknown"));
        assertThrows(IllegalArgumentException.class, () -> StatsdCodec.parse("metric:notanumber|c"));
        assertThrows(IllegalArgumentException.class, () -> StatsdCodec.parse("metric:10|c|@1.5"));
        assertThrows(IllegalArgumentException.class, () -> StatsdCodec.parse("metric:10|c|@0"));
        assertTrue(StatsdCodec.tryParse("bad:packet|x").isEmpty());
    }

    @Test
    void shouldRejectDelimiterInjectionInMetricNameOrTags() {
        assertThrows(IllegalArgumentException.class, () ->
                StatsdMetric.counter("bad:name", 1L, List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                StatsdMetric.counter("ok.name", 1L, List.of("env:prod,injected:1")));
        assertThrows(IllegalArgumentException.class, () ->
                StatsdMetric.gauge("bad.val", Double.NaN, List.of()));
    }
}
