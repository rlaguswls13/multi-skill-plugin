package com.msp.dsl.hostsfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 /etc/hosts parser and comment-preserving safe editor.
 */
public final class HostsFileParserEditor {

    private final List<String> lines;

    private HostsFileParserEditor(List<String> lines) {
        this.lines = new ArrayList<>(lines);
    }

    public static HostsFileParserEditor parse(String content) {
        Objects.requireNonNull(content, "content must not be null");
        String normalized = content.replace("\r\n", "\n");
        if (normalized.isEmpty()) {
            return new HostsFileParserEditor(List.of());
        }
        return new HostsFileParserEditor(List.of(normalized.split("\n", -1)));
    }

    public Optional<String> resolveIp(String hostname) {
        Objects.requireNonNull(hostname, "hostname must not be null");
        for (String line : lines) {
            String stripped = stripComment(line).trim();
            if (stripped.isEmpty()) continue;
            String[] parts = stripped.split("\\s+");
            for (int i = 1; i < parts.length; i++) {
                if (parts[i].equalsIgnoreCase(hostname)) {
                    return Optional.of(parts[0]);
                }
            }
        }
        return Optional.empty();
    }

    public HostsFileParserEditor upsert(String ip, String hostname) {
        Objects.requireNonNull(ip, "ip must not be null");
        Objects.requireNonNull(hostname, "hostname must not be null");
        for (int idx = 0; idx < lines.size(); idx++) {
            String raw = lines.get(idx);
            String stripped = stripComment(raw).trim();
            if (stripped.isEmpty()) continue;
            String[] parts = stripped.split("\\s+");
            if (parts.length == 2 && parts[1].equalsIgnoreCase(hostname)) {
                lines.set(idx, ip + "\t" + hostname);
                return this;
            }
        }
        lines.add(ip + "\t" + hostname);
        return this;
    }

    public String render() {
        return String.join("\n", lines);
    }

    private static String stripComment(String line) {
        int hash = line.indexOf('#');
        return hash >= 0 ? line.substring(0, hash) : line;
    }
}
