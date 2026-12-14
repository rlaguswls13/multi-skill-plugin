package com.msp.net.dkim;

import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * RFC 6376 DKIM DNS TXT record tag-value parser and validator (Pure Java 21).
 */
public final class DkimRecordParser {

    public record DkimRecord(String version, String keyType, String publicKeyBase64,
                             List<String> hashAlgorithms, List<String> serviceTypes,
                             List<String> flags, String notes, Map<String, String> allTags) {
        public boolean isRevoked() {
            return publicKeyBase64 == null || publicKeyBase64.isEmpty();
        }

        public boolean isTestingMode() {
            return flags.contains("y");
        }

        public boolean isStrictSubdomain() {
            return flags.contains("s");
        }
    }

    private DkimRecordParser() {
    }

    public static DkimRecord parse(String txtRecord) {
        Objects.requireNonNull(txtRecord, "txtRecord");
        Map<String, String> tags = new LinkedHashMap<>();
        for (String part : txtRecord.split(";")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            int eq = trimmed.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Malformed DKIM tag: " + trimmed);
            }
            String k = trimmed.substring(0, eq).trim();
            String v = trimmed.substring(eq + 1).trim();
            if (tags.containsKey(k)) {
                throw new IllegalArgumentException("Duplicate DKIM tag: " + k);
            }
            tags.put(k, v);
        }

        String version = tags.getOrDefault("v", "DKIM1");
        if (!"DKIM1".equals(version)) {
            throw new IllegalArgumentException("Unsupported DKIM version: " + version);
        }
        if (!tags.containsKey("p")) {
            throw new IllegalArgumentException("Missing required DKIM 'p' (public key) tag");
        }
        String keyType = tags.getOrDefault("k", "rsa");
        String pubKey = tags.get("p").replaceAll("\\s+", "");
        if (!pubKey.isEmpty()) {
            try {
                Base64.getDecoder().decode(pubKey);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid Base64 in DKIM 'p' tag", e);
            }
        }

        List<String> hashes = splitColon(tags.get("h"));
        List<String> services = splitColon(tags.getOrDefault("s", "*"));
        List<String> flags = splitColon(tags.get("t"));
        String notes = tags.get("n");

        return new DkimRecord(version, keyType, pubKey, hashes, services, flags, notes,
                Collections.unmodifiableMap(tags));
    }

    private static List<String> splitColon(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return java.util.Arrays.stream(raw.split(":"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
