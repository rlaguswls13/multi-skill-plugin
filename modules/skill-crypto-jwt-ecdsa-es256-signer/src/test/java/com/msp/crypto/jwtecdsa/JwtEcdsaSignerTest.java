package com.msp.crypto.jwtecdsa;

import org.junit.jupiter.api.Test;

import java.security.KeyPair;

import static org.junit.jupiter.api.Assertions.*;

class JwtEcdsaSignerTest {

    @Test
    void signsAndVerifiesEs256Token() {
        KeyPair kp = JwtEcdsaSigner.generateKeyPair(JwtEcdsaSigner.Algorithm.ES256);
        String payload = "{\"sub\":\"user-1\",\"role\":\"admin\"}";
        String token = JwtEcdsaSigner.sign(payload, "key-2026", kp.getPrivate(), JwtEcdsaSigner.Algorithm.ES256);

        JwtEcdsaSigner.VerifiedJwt verified = JwtEcdsaSigner.verify(token, kp.getPublic(), JwtEcdsaSigner.Algorithm.ES256);
        assertEquals(payload, verified.payloadJson());
        assertTrue(verified.headerJson().contains("\"kid\":\"key-2026\""));
        assertEquals(JwtEcdsaSigner.Algorithm.ES256, verified.algorithm());
    }

    @Test
    void signsAndVerifiesEs384Token() {
        KeyPair kp = JwtEcdsaSigner.generateKeyPair(JwtEcdsaSigner.Algorithm.ES384);
        String token = JwtEcdsaSigner.sign("{\"sub\":\"svc\"}", kp.getPrivate(), JwtEcdsaSigner.Algorithm.ES384);
        JwtEcdsaSigner.VerifiedJwt verified = JwtEcdsaSigner.verify(token, kp.getPublic(), JwtEcdsaSigner.Algorithm.ES384);
        assertEquals("{\"sub\":\"svc\"}", verified.payloadJson());
    }

    @Test
    void rejectsTamperedPayloadOrWrongKeyOrAlgMismatch() {
        KeyPair kp1 = JwtEcdsaSigner.generateKeyPair(JwtEcdsaSigner.Algorithm.ES256);
        KeyPair kp2 = JwtEcdsaSigner.generateKeyPair(JwtEcdsaSigner.Algorithm.ES256);
        String token = JwtEcdsaSigner.sign("{\"sub\":\"a\"}", kp1.getPrivate(), JwtEcdsaSigner.Algorithm.ES256);
        String[] parts = token.split("\\.");
        String tampered = parts[0] + ".eyJzdWIiOiJiIn0." + parts[2];

        assertThrows(SecurityException.class, () -> JwtEcdsaSigner.verify(tampered, kp1.getPublic(), JwtEcdsaSigner.Algorithm.ES256));
        assertThrows(SecurityException.class, () -> JwtEcdsaSigner.verify(token, kp2.getPublic(), JwtEcdsaSigner.Algorithm.ES256));
        assertThrows(SecurityException.class, () -> JwtEcdsaSigner.verify(token, kp1.getPublic(), JwtEcdsaSigner.Algorithm.ES384));
    }
}
