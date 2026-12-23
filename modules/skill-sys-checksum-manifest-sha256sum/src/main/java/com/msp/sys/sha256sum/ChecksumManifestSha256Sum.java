package com.msp.sys.sha256sum;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * GNU sha256sum-compatible checksum manifest generator, parser, and batch directory verifier.
 */
public final class ChecksumManifestSha256Sum {

    public record VerificationReport(List<String> matched, List<String> mismatched, List<String> missing) {
        public boolean allValid() {
            return mismatched.isEmpty() && missing.isEmpty();
        }
    }

    private ChecksumManifestSha256Sum() {
    }

    public static String sha256Hex(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String generateManifest(Path baseDir, List<String> relativePaths) throws IOException {
        Objects.requireNonNull(baseDir, "baseDir must not be null");
        StringBuilder sb = new StringBuilder();
        for (String rel : relativePaths) {
            byte[] content = Files.readAllBytes(baseDir.resolve(rel));
            sb.append(sha256Hex(content)).append("  ").append(rel.replace('\\', '/')).append('\n');
        }
        return sb.toString();
    }

    public static Map<String, String> parseManifest(String manifestText) {
        Objects.requireNonNull(manifestText, "manifestText must not be null");
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : manifestText.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            int sep = trimmed.indexOf(' ');
            if (sep != 64) {
                throw new IllegalArgumentException("Malformed sha256sum line: " + line);
            }
            String hash = trimmed.substring(0, 64).toLowerCase(Locale.ROOT);
            String path = trimmed.substring(sep).trim();
            if (path.startsWith("*")) path = path.substring(1);
            map.put(path, hash);
        }
        return Collections.unmodifiableMap(map);
    }

    public static VerificationReport verify(Path baseDir, String manifestText) throws IOException {
        Map<String, String> expected = parseManifest(manifestText);
        List<String> matched = new ArrayList<>();
        List<String> mismatched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (var e : expected.entrySet()) {
            Path p = baseDir.resolve(e.getKey());
            if (!Files.exists(p)) {
                missing.add(e.getKey());
            } else {
                String actual = sha256Hex(Files.readAllBytes(p));
                if (actual.equalsIgnoreCase(e.getValue())) matched.add(e.getKey());
                else mismatched.add(e.getKey());
            }
        }
        return new VerificationReport(List.copyOf(matched), List.copyOf(mismatched), List.copyOf(missing));
    }
}
