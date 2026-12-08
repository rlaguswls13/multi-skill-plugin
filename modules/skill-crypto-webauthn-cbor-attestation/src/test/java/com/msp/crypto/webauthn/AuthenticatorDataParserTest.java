package com.msp.crypto.webauthn;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticatorDataParserTest {

    private static final HexFormat HEX = HexFormat.of();

    private static byte[] sha256(String input) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void parsesMinimalAssertionAuthenticatorDataAndVerifiesRpIdHash() throws Exception {
        byte[] rpIdHash = sha256("login.example.com");
        ByteBuffer buf = ByteBuffer.allocate(37);
        buf.put(rpIdHash);
        buf.put((byte) (AuthenticatorFlags.FLAG_UP | AuthenticatorFlags.FLAG_UV)); // 0x05
        buf.putInt(42);

        AuthenticatorData data = AuthenticatorDataParser.parse(buf.array());
        assertTrue(data.matchesRpId("login.example.com"));
        assertFalse(data.matchesRpId("evil.example.com"));
        assertEquals(HEX.formatHex(rpIdHash), data.rpIdHashHex());
        assertTrue(data.flags().userPresent());
        assertTrue(data.flags().userVerified());
        assertFalse(data.flags().backupEligible());
        assertFalse(data.flags().backupState());
        assertFalse(data.flags().attestedCredentialDataIncluded());
        assertFalse(data.flags().extensionDataIncluded());
        assertEquals(42L, data.signCount());
        assertTrue(data.attestedCredentialData().isEmpty());
        assertTrue(data.extensionDataCbor().isEmpty());
    }

    @Test
    void parsesAllFlagBitsAndUnsigned32BitSignCount() throws Exception {
        byte[] rpIdHash = sha256("passkey.example.org");
        ByteBuffer buf = ByteBuffer.allocate(37);
        buf.put(rpIdHash);
        buf.put((byte) (AuthenticatorFlags.FLAG_UP | AuthenticatorFlags.FLAG_UV
                | AuthenticatorFlags.FLAG_BE | AuthenticatorFlags.FLAG_BS)); // 0x1D
        buf.putInt(0x80000001); // 2147483649 unsigned

        AuthenticatorData data = AuthenticatorDataParser.parse(buf.array());
        assertTrue(data.flags().userPresent());
        assertTrue(data.flags().userVerified());
        assertTrue(data.flags().backupEligible());
        assertTrue(data.flags().backupState());
        assertEquals(2147483649L, data.signCount());
    }

    @Test
    void parsesAttestedCredentialDataWithAaguidCredentialIdAndCoseKey() throws Exception {
        byte[] rpIdHash = sha256("webauthn.io");
        byte[] aaguid = HEX.parseHex("f8a011f38c0a4d15800617111f9edc7d");
        byte[] credId = HEX.parseHex("0102030405060708090a0b0c0d0e0f10");
        // Minimal CBOR map {1: 2, 3: -7} -> a2 01 02 03 26
        byte[] coseKey = HEX.parseHex("a201020326");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(rpIdHash);
        out.write((byte) (AuthenticatorFlags.FLAG_UP | AuthenticatorFlags.FLAG_AT)); // 0x41
        out.write(ByteBuffer.allocate(4).putInt(1).array());
        out.write(aaguid);
        out.write(ByteBuffer.allocate(2).putShort((short) credId.length).array());
        out.write(credId);
        out.write(coseKey);

        AuthenticatorData data = AuthenticatorDataParser.parse(out.toByteArray());
        assertTrue(data.flags().attestedCredentialDataIncluded());
        AttestedCredentialData acd = data.attestedCredentialData().orElseThrow();
        assertEquals(UUID.fromString("f8a011f3-8c0a-4d15-8006-17111f9edc7d"), acd.aaguidUuid());
        assertEquals(16, acd.credentialIdLength());
        assertArrayEquals(credId, acd.credentialId());
        assertArrayEquals(coseKey, acd.credentialPublicKeyCbor());
        assertEquals(Base64.getUrlEncoder().withoutPadding().encodeToString(credId), acd.credentialIdBase64Url());
    }

    @Test
    void parsesCombinedAttestedCredentialDataAndCborExtensions() throws Exception {
        byte[] rpIdHash = sha256("corp.internal");
        byte[] aaguid = new byte[16];
        byte[] credId = "cred-id-99".getBytes(StandardCharsets.US_ASCII);
        // CBOR map {1: 2, 3: -7} -> a2 01 02 03 26
        byte[] coseKey = HEX.parseHex("a201020326");
        // CBOR map {"hmac-secret": true} -> a1 6b "hmac-secret" f5
        ByteArrayOutputStream extOut = new ByteArrayOutputStream();
        extOut.write(0xA1);
        extOut.write(0x6B);
        extOut.write("hmac-secret".getBytes(StandardCharsets.UTF_8));
        extOut.write(0xF5);
        byte[] extCbor = extOut.toByteArray();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(rpIdHash);
        out.write((byte) (AuthenticatorFlags.FLAG_UP | AuthenticatorFlags.FLAG_AT | AuthenticatorFlags.FLAG_ED)); // 0xC1
        out.write(ByteBuffer.allocate(4).putInt(7).array());
        out.write(aaguid);
        out.write(ByteBuffer.allocate(2).putShort((short) credId.length).array());
        out.write(credId);
        out.write(coseKey);
        out.write(extCbor);

        AuthenticatorData data = AuthenticatorDataParser.parse(out.toByteArray());
        assertTrue(data.flags().attestedCredentialDataIncluded());
        assertTrue(data.flags().extensionDataIncluded());
        assertArrayEquals(coseKey, data.attestedCredentialData().orElseThrow().credentialPublicKeyCbor());
        assertArrayEquals(extCbor, data.extensionDataCbor().orElseThrow());
    }

    @Test
    void parsesBase64UrlEncodedAuthenticatorData() throws Exception {
        byte[] rpIdHash = sha256("api.example.com");
        ByteBuffer buf = ByteBuffer.allocate(37);
        buf.put(rpIdHash);
        buf.put((byte) AuthenticatorFlags.FLAG_UP);
        buf.putInt(100);

        String b64Url = Base64.getUrlEncoder().withoutPadding().encodeToString(buf.array());
        AuthenticatorData data = AuthenticatorDataParser.parseBase64Url(b64Url);
        assertTrue(data.matchesRpId("api.example.com"));
        assertEquals(100L, data.signCount());
    }

    @Test
    void rejectsTruncatedPayloadTruncatedAttestedDataAndUnexpectedTrailingBytes() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> AuthenticatorDataParser.parse(null));
        assertThrows(IllegalArgumentException.class, () -> AuthenticatorDataParser.parse(new byte[36]));
        assertThrows(IllegalArgumentException.class, () -> AuthenticatorDataParser.parseBase64Url("  "));

        // AT flag set but missing AAGUID/credIdLen
        byte[] truncatedAt = new byte[40];
        truncatedAt[32] = (byte) AuthenticatorFlags.FLAG_AT;
        assertThrows(IllegalArgumentException.class, () -> AuthenticatorDataParser.parse(truncatedAt));

        // Neither AT nor ED set, but extra trailing bytes exist
        byte[] trailing = new byte[40];
        trailing[32] = (byte) AuthenticatorFlags.FLAG_UP;
        assertThrows(IllegalArgumentException.class, () -> AuthenticatorDataParser.parse(trailing));
    }
}
