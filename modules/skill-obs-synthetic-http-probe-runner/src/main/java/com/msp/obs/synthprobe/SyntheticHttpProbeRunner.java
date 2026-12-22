package com.msp.obs.synthprobe;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Multi-endpoint synthetic HTTP monitor verifying response status code, required body substring,
 * and latency SLA with an injectable {@link ProbeTransport} for deterministic offline testing.
 */
public final class SyntheticHttpProbeRunner {

    public record ProbeSpec(String name, String url, int expectedStatus, String expectedBodyContains, Duration maxLatency) {
        public ProbeSpec {
            Objects.requireNonNull(name, "name cannot be null");
            Objects.requireNonNull(url, "url cannot be null");
            Objects.requireNonNull(maxLatency, "maxLatency cannot be null");
        }
    }

    public record TransportResponse(int statusCode, String body, Duration latency) {}

    @FunctionalInterface
    public interface ProbeTransport {
        TransportResponse execute(ProbeSpec spec) throws Exception;
    }

    public record ProbeOutcome(String name, boolean healthy, int statusCode, Duration latency, String failureReason) {}

    private final ProbeTransport transport;

    public SyntheticHttpProbeRunner(ProbeTransport transport) {
        this.transport = Objects.requireNonNull(transport, "transport cannot be null");
    }

    public static SyntheticHttpProbeRunner defaultHttp() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        return new SyntheticHttpProbeRunner(spec -> {
            long start = System.nanoTime();
            HttpRequest req = HttpRequest.newBuilder(URI.create(spec.url()))
                    .timeout(spec.maxLatency().multipliedBy(2))
                    .GET()
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            return new TransportResponse(resp.statusCode(), resp.body(), Duration.ofNanos(System.nanoTime() - start));
        });
    }

    public List<ProbeOutcome> runAll(List<ProbeSpec> specs) {
        Objects.requireNonNull(specs, "specs cannot be null");
        List<ProbeOutcome> outcomes = new ArrayList<>(specs.size());
        for (ProbeSpec spec : specs) {
            outcomes.add(runOne(spec));
        }
        return List.copyOf(outcomes);
    }

    public ProbeOutcome runOne(ProbeSpec spec) {
        Objects.requireNonNull(spec, "spec cannot be null");
        try {
            TransportResponse resp = transport.execute(spec);
            if (resp.statusCode() != spec.expectedStatus()) {
                return new ProbeOutcome(spec.name(), false, resp.statusCode(), resp.latency(),
                        "Expected HTTP " + spec.expectedStatus() + " but got " + resp.statusCode());
            }
            if (spec.expectedBodyContains() != null && !spec.expectedBodyContains().isEmpty()
                    && (resp.body() == null || !resp.body().contains(spec.expectedBodyContains()))) {
                return new ProbeOutcome(spec.name(), false, resp.statusCode(), resp.latency(),
                        "Body missing expected token: " + spec.expectedBodyContains());
            }
            if (resp.latency().compareTo(spec.maxLatency()) > 0) {
                return new ProbeOutcome(spec.name(), false, resp.statusCode(), resp.latency(),
                        "Latency " + resp.latency().toMillis() + "ms exceeded SLA " + spec.maxLatency().toMillis() + "ms");
            }
            return new ProbeOutcome(spec.name(), true, resp.statusCode(), resp.latency(), null);
        } catch (Exception e) {
            return new ProbeOutcome(spec.name(), false, 0, Duration.ZERO, e.getMessage());
        }
    }
}
