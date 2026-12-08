package com.msp.crypto.shamir;

import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * Immutable Shamir secret share holding its GF(256) x-coordinate (1..255),
 * y-coordinate payload bytes, and (threshold, totalShares) metadata.
 */
public record Share(int index, byte[] data, int threshold, int totalShares) {

    private static final String ENCODING_VERSION = "v1";

    public Share {
        if (index < 1 || index > 255) {
            throw new IllegalArgumentException("Share index must be between 1 and 255, got: " + index);
        }
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Share data must not be null or empty");
        }
        if (threshold < 2 || threshold > 255) {
            throw new IllegalArgumentException("threshold must be between 2 and 255, got: " + threshold);
        }
        if (totalShares < threshold || totalShares > 255) {
            throw new IllegalArgumentException(
                    "totalShares must be between threshold (" + threshold + ") and 255, got: " + totalShares);
        }
        data = data.clone();
    }

    @Override
    public byte[] data() {
        return data.clone();
    }

    /**
     * Encodes this share into a portable ASCII token: {@code v1:<index>:<threshold>:<totalShares>:<base64url>}.
     */
    public String encode() {
        String b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(data);
        return ENCODING_VERSION + ":" + index + ":" + threshold + ":" + totalShares + ":" + b64;
    }

    /**
     * Decodes a share produced by {@link #encode()}.
     */
    public static Share decode(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalArgumentException("Encoded share must not be null or blank");
        }
        String[] parts = encoded.split(":", -1);
        if (parts.length != 5 || !ENCODING_VERSION.equals(parts[0])) {
            throw new IllegalArgumentException("Invalid encoded share format");
        }
        try {
            int idx = Integer.parseInt(parts[1]);
            int t = Integer.parseInt(parts[2]);
            int n = Integer.parseInt(parts[3]);
            byte[] payload = Base64.getUrlDecoder().decode(parts[4]);
            return new Share(idx, payload, t, n);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Malformed encoded share: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Share other)) return false;
        return index == other.index
                && threshold == other.threshold
                && totalShares == other.totalShares
                && Arrays.equals(data, other.data);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(index, threshold, totalShares);
        return 31 * result + Arrays.hashCode(data);
    }
}
