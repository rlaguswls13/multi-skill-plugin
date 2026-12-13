package com.msp.crypto.pemconv;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable representation of a PEM block ({@code -----BEGIN LABEL----- ... -----END LABEL-----}).
 */
public record PemBlock(String label, byte[] derBytes) {

    private static final Pattern PEM_PATTERN = Pattern.compile(
            "-----BEGIN ([A-Z0-9 ]+)-----\\s*([A-Za-z0-9+/=\\r\\n\\s]+?)\\s*-----END ([A-Z0-9 ]+)-----");

    public PemBlock {
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(derBytes, "derBytes must not be null");
        String trimmed = label.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("PEM label must not be blank");
        }
        if (derBytes.length == 0) {
            throw new IllegalArgumentException("DER bytes must not be empty");
        }
        label = trimmed;
        derBytes = derBytes.clone();
    }

    @Override
    public byte[] derBytes() {
        return derBytes.clone();
    }

    /**
     * Formats this block as RFC 7468 PEM with 64-character Base64 lines and LF endings.
     */
    public String toPem() {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(derBytes);
        return "-----BEGIN " + label + "-----\n" + base64 + "\n-----END " + label + "-----\n";
    }

    /**
     * Parses a PEM-encoded string into its label and raw DER bytes.
     */
    public static PemBlock parse(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalArgumentException("PEM input must not be null or blank");
        }
        Matcher matcher = PEM_PATTERN.matcher(pem.trim());
        if (!matcher.find()) {
            throw new IllegalArgumentException("Invalid PEM format: missing BEGIN/END boundaries");
        }
        String beginLabel = matcher.group(1).trim();
        String body = matcher.group(2).replaceAll("\\s+", "");
        String endLabel = matcher.group(3).trim();
        if (!beginLabel.equals(endLabel)) {
            throw new IllegalArgumentException(
                    "Mismatched PEM boundaries: BEGIN " + beginLabel + " vs END " + endLabel);
        }
        byte[] der;
        try {
            der = Base64.getDecoder().decode(body);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid Base64 content in PEM block", e);
        }
        return new PemBlock(beginLabel, der);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PemBlock other)) return false;
        return label.equals(other.label) && Arrays.equals(derBytes, other.derBytes);
    }

    @Override
    public int hashCode() {
        return 31 * label.hashCode() + Arrays.hashCode(derBytes);
    }
}
