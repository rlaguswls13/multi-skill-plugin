package com.msp.cloud.compliance;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Pure Java 21 SOC2/ISO27001 compliance config and permission snapshot exporter with SHA-256 digest.
 */
public final class ComplianceAuditSnapshotExporter {

    private static final List<String> SECRET_KEYWORDS = List.of("SECRET", "PASSWORD", "TOKEN", "PRIVATE_KEY", "API_KEY");

    public record ComplianceSnapshot(String framework, Instant generatedAt, String canonicalJson, String sha256Hex) {
    }

    private ComplianceAuditSnapshotExporter() {
    }

    public static ComplianceSnapshot export(
            String framework,
            Instant generatedAt,
            Map<String, String> config,
            Map<String, Set<String>> rolePermissions) {
        Objects.requireNonNull(framework, "framework must not be null");
        Objects.requireNonNull(generatedAt, "generatedAt must not be null");
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(rolePermissions, "rolePermissions must not be null");

        TreeMap<String, String> sortedConfig = new TreeMap<>();
        config.forEach((k, v) -> sortedConfig.put(k, isSensitive(k) ? "***REDACTED***" : v));

        TreeMap<String, TreeSet<String>> sortedRoles = new TreeMap<>();
        rolePermissions.forEach((role, perms) -> sortedRoles.put(role, new TreeSet<>(perms)));

        StringBuilder json = new StringBuilder();
        json.append("{\"framework\":\"").append(escape(framework))
                .append("\",\"generatedAt\":\"").append(generatedAt).append("\",\"config\":{");
        boolean first = true;
        for (Map.Entry<String, String> e : sortedConfig.entrySet()) {
            if (!first) json.append(',');
            first = false;
            json.append('"').append(escape(e.getKey())).append("\":\"").append(escape(e.getValue())).append('"');
        }
        json.append("},\"roles\":{");
        first = true;
        for (Map.Entry<String, TreeSet<String>> e : sortedRoles.entrySet()) {
            if (!first) json.append(',');
            first = false;
            json.append('"').append(escape(e.getKey())).append("\":[");
            boolean pFirst = true;
            for (String p : e.getValue()) {
                if (!pFirst) json.append(',');
                pFirst = false;
                json.append('"').append(escape(p)).append('"');
            }
            json.append(']');
        }
        json.append("}}");
        String payload = json.toString();
        return new ComplianceSnapshot(framework, generatedAt, payload, sha256(payload));
    }

    private static boolean isSensitive(String key) {
        String upper = key.toUpperCase(Locale.ROOT);
        return SECRET_KEYWORDS.stream().anyMatch(upper::contains);
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
