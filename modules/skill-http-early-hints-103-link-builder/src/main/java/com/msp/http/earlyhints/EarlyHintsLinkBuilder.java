package com.msp.http.earlyhints;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * RFC 8297 HTTP 103 Early Hints {@code Link} header builder for {@code preload},
 * {@code preconnect}, and {@code modulepreload} resource hints.
 */
public final class EarlyHintsLinkBuilder {

    public record Hint(String uri, String rel, String asType, String crossorigin, String fetchPriority, boolean nopush) {
        public Hint {
            Objects.requireNonNull(uri, "uri cannot be null");
            Objects.requireNonNull(rel, "rel cannot be null");
            if (uri.isBlank() || uri.indexOf('<') >= 0 || uri.indexOf('>') >= 0) {
                throw new IllegalArgumentException("Invalid hint URI: " + uri);
            }
        }

        public String toHeaderValue() {
            StringBuilder sb = new StringBuilder();
            sb.append('<').append(uri).append(">; rel=").append(rel);
            if (asType != null && !asType.isBlank()) {
                sb.append("; as=").append(asType);
            }
            if (crossorigin != null) {
                if (crossorigin.isEmpty()) {
                    sb.append("; crossorigin");
                } else {
                    sb.append("; crossorigin=").append(crossorigin);
                }
            }
            if (fetchPriority != null && !fetchPriority.isBlank()) {
                sb.append("; fetchpriority=").append(fetchPriority);
            }
            if (nopush) {
                sb.append("; nopush");
            }
            return sb.toString();
        }
    }

    private final List<Hint> hints = new ArrayList<>();

    public EarlyHintsLinkBuilder preload(String uri, String asType) {
        hints.add(new Hint(uri, "preload", asType, null, null, false));
        return this;
    }

    public EarlyHintsLinkBuilder preloadFont(String uri) {
        hints.add(new Hint(uri, "preload", "font", "anonymous", "high", false));
        return this;
    }

    public EarlyHintsLinkBuilder preconnect(String origin, boolean crossorigin) {
        hints.add(new Hint(origin, "preconnect", null, crossorigin ? "" : null, null, false));
        return this;
    }

    public EarlyHintsLinkBuilder modulePreload(String uri) {
        hints.add(new Hint(uri, "modulepreload", "script", null, null, false));
        return this;
    }

    public EarlyHintsLinkBuilder add(Hint hint) {
        hints.add(Objects.requireNonNull(hint, "hint cannot be null"));
        return this;
    }

    public List<String> buildHeaderLines() {
        return hints.stream().map(Hint::toHeaderValue).toList();
    }

    public String buildCombinedHeader() {
        return String.join(", ", buildHeaderLines());
    }

    public String buildHttp103ResponseBlock() {
        StringBuilder sb = new StringBuilder("HTTP/1.1 103 Early Hints\r\n");
        for (String line : buildHeaderLines()) {
            sb.append("Link: ").append(line).append("\r\n");
        }
        sb.append("\r\n");
        return sb.toString();
    }
}
