package com.msp.crypto.webauthn;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Optional Attested Credential Data section of WebAuthn FIDO2 AuthenticatorData
 * (16-byte AAGUID, 2-byte big-endian credentialIdLength, credentialId, and COSE public key CBOR bytes).
 */
public record AttestedCredentialData(
        byte[] aaguid,
        byte[] credentialId,
        byte[] credentialPublicKeyCbor) {

    public static final int AAGUID_LENGTH = 16;

    public AttestedCredentialData {
        if (aaguid == null || aaguid.length != AAGUID_LENGTH) {
            throw new IllegalArgumentException("aaguid must be exactly " + AAGUID_LENGTH + " bytes");
        }
        if (credentialId == null) {
            throw new IllegalArgumentException("credentialId must not be null");
        }
        if (credentialPublicKeyCbor == null) {
            throw new IllegalArgumentException("credentialPublicKeyCbor must not be null");
        }
        aaguid = Arrays.copyOf(aaguid, aaguid.length);
        credentialId = Arrays.copyOf(credentialId, credentialId.length);
        credentialPublicKeyCbor = Arrays.copyOf(credentialPublicKeyCbor, credentialPublicKeyCbor.length);
    }

    @Override
    public byte[] aaguid() {
        return Arrays.copyOf(aaguid, aaguid.length);
    }

    @Override
    public byte[] credentialId() {
        return Arrays.copyOf(credentialId, credentialId.length);
    }

    @Override
    public byte[] credentialPublicKeyCbor() {
        return Arrays.copyOf(credentialPublicKeyCbor, credentialPublicKeyCbor.length);
    }

    public int credentialIdLength() {
        return credentialId.length;
    }

    public UUID aaguidUuid() {
        ByteBuffer buf = ByteBuffer.wrap(aaguid);
        return new UUID(buf.getLong(), buf.getLong());
    }

    public String credentialIdBase64Url() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(credentialId);
    }

    public String credentialIdHex() {
        return HexFormat.of().formatHex(credentialId);
    }
}
