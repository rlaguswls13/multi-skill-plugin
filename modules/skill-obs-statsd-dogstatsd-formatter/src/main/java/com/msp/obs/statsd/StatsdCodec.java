package com.msp.obs.statsd;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 StatsD and DogStatsD wire-protocol formatter and parser.
 *
 * <p>Wire format: {@code metric.name:value|type|@sampleRate|#tag1:v1,tag2:v2}</p>
 */
public final class StatsdCodec {

    private StatsdCodec() {
    }

    public static String format(StatsdMetric metric) {
        Objects.requireNonNull(metric, "metric must not be null");
        StringBuilder sb = new StringBuilder(64);
        sb.append(metric.name())
                .append(':')
                .append(metric.value())
                .append('|')
                .append(metric.type().code());

        if (metric.sampleRate() != null) {
            sb.append("|@").append(StatsdMetric.formatNumber(metric.sampleRate()));
        }

        if (!metric.tags().isEmpty()) {
            sb.append("|#");
            for (int i = 0; i < metric.tags().size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(metric.tags().get(i));
            }
        }
        return sb.toString();
    }

    public static String formatBatch(List<StatsdMetric> metrics) {
        Objects.requireNonNull(metrics, "metrics must not be null");
        StringBuilder sb = new StringBuilder(metrics.size() * 64);
        for (int i = 0; i < metrics.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(format(metrics.get(i)));
        }
        return sb.toString();
    }

    public static StatsdMetric parse(String packet) {
        if (packet == null || packet.isBlank()) {
            throw new IllegalArgumentException("StatsD packet must not be null or blank");
        }
        String trimmed = packet.trim();
        if (trimmed.indexOf('\n') >= 0 || trimmed.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Single packet must not contain newlines; use parseBatch");
        }

        String[] sections = trimmed.split("\\|", -1);
        if (sections.length < 2) {
            throw new IllegalArgumentException("Malformed StatsD packet (missing '|type'): " + packet);
        }

        String nameAndValue = sections[0];
        int colonIdx = nameAndValue.indexOf(':');
        if (colonIdx <= 0 || colonIdx == nameAndValue.length() - 1) {
            throw new IllegalArgumentException("Malformed StatsD metric name:value section: " + nameAndValue);
        }

        String name = nameAndValue.substring(0, colonIdx);
        String value = nameAndValue.substring(colonIdx + 1);
        StatsdMetricType type = StatsdMetricType.fromCode(sections[1]);

        Double sampleRate = null;
        List<String> tags = List.of();

        for (int i = 2; i < sections.length; i++) {
            String section = sections[i];
            if (section.isEmpty()) {
                throw new IllegalArgumentException("Empty section in StatsD packet: " + packet);
            }
            if (section.startsWith("@")) {
                if (sampleRate != null) {
                    throw new IllegalArgumentException("Duplicate sample rate section in StatsD packet: " + packet);
                }
                String rateText = section.substring(1);
                try {
                    sampleRate = Double.parseDouble(rateText);
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("Invalid sample rate: " + rateText, ex);
                }
            } else if (section.startsWith("#")) {
                if (!tags.isEmpty()) {
                    throw new IllegalArgumentException("Duplicate tag section in StatsD packet: " + packet);
                }
                String tagBody = section.substring(1);
                if (!tagBody.isEmpty()) {
                    tags = Arrays.asList(tagBody.split(",", -1));
                }
            } else {
                throw new IllegalArgumentException("Unsupported StatsD packet section: " + section);
            }
        }

        return new StatsdMetric(name, value, type, sampleRate, tags);
    }

    public static Optional<StatsdMetric> tryParse(String packet) {
        try {
            return Optional.of(parse(packet));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public static List<StatsdMetric> parseBatch(String payload) {
        if (payload == null || payload.isBlank()) {
            return List.of();
        }
        String[] lines = payload.split("\\r?\\n");
        List<StatsdMetric> result = new ArrayList<>(lines.length);
        for (String line : lines) {
            if (!line.isBlank()) {
                result.add(parse(line));
            }
        }
        return List.copyOf(result);
    }
}
