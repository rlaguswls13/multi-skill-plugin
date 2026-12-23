package com.msp.dsl.sshconfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 ~/.ssh/config Host wildcard pattern matcher and first-match-wins option resolver.
 */
public final class SshConfigHostResolver {

    private record HostBlock(List<String> patterns, Map<String, String> options) {
    }

    private final List<HostBlock> blocks;

    private SshConfigHostResolver(List<HostBlock> blocks) {
        this.blocks = blocks;
    }

    public static SshConfigHostResolver parse(String sshConfig) {
        Objects.requireNonNull(sshConfig, "sshConfig must not be null");
        List<HostBlock> blocks = new ArrayList<>();
        HostBlock current = null;
        for (String rawLine : sshConfig.replace("\r\n", "\n").split("\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] kv = line.split("[\\s=]+", 2);
            if (kv.length < 2) continue;
            String key = kv[0].toLowerCase(Locale.ROOT);
            String val = kv[1].trim();
            if ("host".equals(key)) {
                current = new HostBlock(List.of(val.split("\\s+")), new LinkedHashMap<>());
                blocks.add(current);
            } else if (current != null) {
                current.options().putIfAbsent(key, val);
            }
        }
        return new SshConfigHostResolver(List.copyOf(blocks));
    }

    /** Resolves effective options (lowercased keys) using SSH first-match-wins semantics. */
    public Map<String, String> resolve(String hostAlias) {
        Objects.requireNonNull(hostAlias, "hostAlias must not be null");
        Map<String, String> effective = new LinkedHashMap<>();
        for (HostBlock block : blocks) {
            if (matchesAny(hostAlias, block.patterns())) {
                for (Map.Entry<String, String> e : block.options().entrySet()) {
                    effective.putIfAbsent(e.getKey(), e.getValue());
                }
            }
        }
        return Collections.unmodifiableMap(effective);
    }

    private static boolean matchesAny(String host, List<String> patterns) {
        boolean matched = false;
        for (String pat : patterns) {
            if (pat.startsWith("!")) {
                if (wildcardMatch(host, pat.substring(1))) {
                    return false;
                }
            } else if (wildcardMatch(host, pat)) {
                matched = true;
            }
        }
        return matched;
    }

    private static boolean wildcardMatch(String text, String pattern) {
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            switch (c) {
                case '*' -> regex.append(".*");
                case '?' -> regex.append('.');
                default -> {
                    if ("\\.[]{}()+-^$|".indexOf(c) >= 0) regex.append('\\');
                    regex.append(c);
                }
            }
        }
        regex.append('$');
        return text.matches(regex.toString());
    }
}
