package com.msp.net.doh;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.Objects;

/**
 * Pure Java 21 RFC 8484 DNS-over-HTTPS (DoH) binary wire client.
 *
 * <p>Supports both {@code POST} ({@code application/dns-message} body) and
 * {@code GET} ({@code ?dns=<base64url-no-padding>}) transports using {@link HttpClient}.</p>
 */
public final class DohWireClient {

    public static final String DNS_MESSAGE_MEDIA_TYPE = "application/dns-message";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    private final URI endpoint;
    private final Duration timeout;
    private final HttpClient httpClient;

    public DohWireClient(URI endpoint, Duration timeout, HttpClient httpClient) {
        this.endpoint = Objects.requireNonNull(endpoint, "endpoint must not be null");
        this.timeout = validateTimeout(timeout);
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient must not be null");
    }

    public static DohWireClient of(URI endpoint) {
        return of(endpoint, DEFAULT_TIMEOUT);
    }

    public static DohWireClient of(URI endpoint, Duration timeout) {
        Duration validTimeout = validateTimeout(timeout);
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(validTimeout)
                .build();
        return new DohWireClient(endpoint, validTimeout, client);
    }

    public URI endpoint() {
        return endpoint;
    }

    /**
     * Queries a domain record using RFC 8484 HTTP POST.
     */
    public DnsMessage query(String domain, DnsRecordType type) throws IOException, InterruptedException {
        return query(domain, type, DohMethod.POST);
    }

    /**
     * Queries a domain record using the specified RFC 8484 HTTP method ({@code POST} or {@code GET}).
     */
    public DnsMessage query(String domain, DnsRecordType type, DohMethod method)
            throws IOException, InterruptedException {
        Objects.requireNonNull(method, "method must not be null");
        byte[] wireQuery = DnsWireCodec.encodeQuery(domain, type);
        return sendWireQuery(wireQuery, method);
    }

    /**
     * Sends a pre-encoded RFC 1035 DNS wire query to the configured DoH endpoint.
     */
    public DnsMessage sendWireQuery(byte[] wireQuery, DohMethod method) throws IOException, InterruptedException {
        Objects.requireNonNull(wireQuery, "wireQuery must not be null");
        Objects.requireNonNull(method, "method must not be null");

        HttpRequest request = (method == DohMethod.POST)
                ? buildPostRequest(endpoint, wireQuery, timeout)
                : buildGetRequest(endpoint, wireQuery, timeout);

        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new IOException("DoH server returned non-2xx HTTP status: " + status);
        }
        byte[] body = response.body();
        if (body == null || body.length < 12) {
            throw new IOException("DoH server returned empty or truncated DNS wire response");
        }
        return DnsWireCodec.decode(body);
    }

    /**
     * Builds an RFC 8484 HTTP POST request carrying {@code application/dns-message}.
     */
    public static HttpRequest buildPostRequest(URI endpoint, byte[] wireQuery, Duration timeout) {
        Objects.requireNonNull(endpoint, "endpoint must not be null");
        Objects.requireNonNull(wireQuery, "wireQuery must not be null");
        validateTimeout(timeout);
        return HttpRequest.newBuilder(endpoint)
                .timeout(timeout)
                .header("Accept", DNS_MESSAGE_MEDIA_TYPE)
                .header("Content-Type", DNS_MESSAGE_MEDIA_TYPE)
                .POST(HttpRequest.BodyPublishers.ofByteArray(wireQuery))
                .build();
    }

    /**
     * Builds an RFC 8484 HTTP GET request with {@code ?dns=<base64url-without-padding>}.
     */
    public static HttpRequest buildGetRequest(URI endpoint, byte[] wireQuery, Duration timeout) {
        Objects.requireNonNull(endpoint, "endpoint must not be null");
        Objects.requireNonNull(wireQuery, "wireQuery must not be null");
        validateTimeout(timeout);
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(wireQuery);
        String base = endpoint.toString();
        String separator = base.contains("?") ? "&" : "?";
        URI getUri = URI.create(base + separator + "dns=" + encoded);
        return HttpRequest.newBuilder(getUri)
                .timeout(timeout)
                .header("Accept", DNS_MESSAGE_MEDIA_TYPE)
                .GET()
                .build();
    }

    private static Duration validateTimeout(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive: " + timeout);
        }
        return timeout;
    }
}
