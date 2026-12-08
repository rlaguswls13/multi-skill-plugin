package com.msp.crypto.webauthn;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Parsed WebAuthn FIDO2 AuthenticatorData structure.
 */
public record AuthenticatorData(
        byte[] rpIdHash,
        AuthenticatorFlags flags,
        long signCount,
        Optional<AttestedCredentialData> attestedCredentialData,
        Optional<byte[]> extensionDataCbor) {

    public static final int RP_ID_HASH_LENGTH = 32;

    public AuthenticatorData {
        if (rpIdHash == null || rpIdHash.length != RP_ID_HASH_LENGTH) {
            throw new IllegalArgumentException("rpIdHash must be exactly " + RP_ID_HASH_LENGTH + " bytes");
        }
        if (flags == null) {
            throw new IllegalArgumentException("flags must not be null");
        }
        if (signCount < 0 || signCount > 0xFFFFFFFFL) {
            throw new IllegalArgumentException("signCount must be an unsigned 32-bit integer");
        }
        if (attestedCredentialData == null) {
            throw new IllegalArgumentException("attestedCredentialData must not be null");
        }
        if (extensionDataCbor == null) {
            throw new IllegalArgumentException("extensionDataCbor must not be null");
        }
        rpIdHash = Arrays.copyOf(rpIdHash, rpIdHash.length);
        extensionDataCbor = extensionDataCbor.map(bytes -> Arrays.copyOf(bytes, bytes.length));
    }

    @Override
    public byte[] rpIdHash() {
        return Arrays.copyOf(rpIdHash, rpIdHash.length);
    }

    @Override
    public Optional<byte[]> extensionDataCbor() {
        return extensionDataCbor.map(bytes -> Arrays.copyOf(bytes, bytes.length));
    }

    public String rpIdHashHex() {
        return HexFormat.of().formatHex(rpIdHash);
    }

    /**
     * Constant-time verification that {@code SHA-256(rpId)} equals {@link #rpIdHash()}.
     */
    public boolean matchesRpId(String rpId) {
        if (rpId == null || rpId.isBlank()) {
            return false;
        }
        try {
            byte[] expected = MessageDigest.getInstance("SHA-256")
                    .digest(rpId.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(expected, rpIdHash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
