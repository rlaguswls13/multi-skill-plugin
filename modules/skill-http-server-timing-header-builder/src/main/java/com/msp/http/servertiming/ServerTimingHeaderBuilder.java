package com.msp.http.servertiming;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * W3C {@code Server-Timing} HTTP response header builder and lightweight parser for exposing
 * backend latency metrics (DB, cache, total) to browser DevTools and APM agents.
 */
public final class ServerTimingHeaderBuilder {

    public record Metric(String name, Double durationMs, String description) {
        public Metric {
            Objects.requireNonNull(name, "name cannot be null");
            if (name.isBlank() || !name.matches("[A-Za-z0-9!#$%&'*+\\-.^_`|~]+")) {
                throw new IllegalArgumentException("Invalid Server-Timing metric token: " + name);
            }
            if (durationMs != null && (Double.isNaN(durationMs) || durationMs < 0)) {
                throw new IllegalArgumentException("durationMs must be non-negative");
            }
        }
    }

    private final List<Metric> metrics = new ArrayList<>();

    public ServerTimingHeaderBuilder add(String name, Double durationMs, String description) {
        metrics.add(new Metric(name, durationMs, description));
        return this;
    }

    public ServerTimingHeaderBuilder addDuration(String name, double durationMs) {
        return add(name, durationMs, null);
    }

    public ServerTimingHeaderBuilder addDescription(String name, String description) {
        return add(name, null, description);
    }

    public String build() {
        StringBuilder sb = new StringBuilder();
        for (Metric m : metrics) {
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(m.name());
            if (m.durationMs() != null) {
                sb.append(";dur=").append(String.format(Locale.ROOT, "%.2f", m.durationMs()));
            }
            if (m.description() != null) {
                sb.append(";desc=\"").append(m.description().replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
            }
        }
        return sb.toString();
    }

    public static List<Metric> parse(String header) {
        if (header == null || header.isBlank()) {
            return List.of();
        }
        List<Metric> out = new ArrayList<>();
        for (String raw : header.split(",")) {
            String item = raw.trim();
            if (item.isEmpty()) {
                continue;
            }
            String[] parts = item.split(";");
            String name = parts[0].trim();
            Double dur = null;
            String desc = null;
            for (int i = 1; i < parts.length; i++) {
                String p = parts[i].trim();
                if (p.startsWith("dur=")) {
                    dur = Double.parseDouble(p.substring(4).trim());
                } else if (p.startsWith("desc=")) {
                    String val = p.substring(5).trim();
                    if (val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2) {
                        val = val.substring(1, val.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
                    }
                    desc = val;
                }
            }
            out.add(new Metric(name, dur, desc));
        }
        return List.copyOf(out);
    }
}
