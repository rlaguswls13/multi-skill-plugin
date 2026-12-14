package com.msp.crypto.jwteddsa;

import org.junit.jupiter.api.Test;

import java.security.KeyPair;

import static org.junit.jupiter.api.Assertions.*;

class JwtEdDsaSignerTest {

    @Test
    void signsAndVerifiesEd25519Jwt() {
        KeyPair kp = JwtEdDsaSigner.generateKeyPair();
        String token = JwtEdDsaSigner.sign("{\"sub\":\"ed-user\"}", "ed-1", kp.getPrivate());
        JwtEdDsaSigner.VerifiedEdJwt verified = JwtEdDsaSigner.verify(token, kp.getPublic());
        assertEquals("{\"sub\":\"ed-user\"}", verified.payloadJson());
        assertTrue(verified.headerJson().contains("\"kid\":\"ed-1\""));
    }

    @Test
    void rejectsWrongPublicKeyAndTamperedToken() {
        KeyPair kp1 = JwtEdDsaSigner.generateKeyPair();
        KeyPair kp2 = JwtEdDsaSigner.generateKeyPair();
        String token = JwtEdDsaSigner.sign("{\"sub\":\"a\"}", kp1.getPrivate());
        String[] parts = token.split("\\.");
        assertThrows(SecurityException.class, () -> JwtEdDsaSigner.verify(token, kp2.getPublic()));
        assertThrows(SecurityException.class, () -> JwtEdDsaSigner.verify(parts[0] + ".e30." + parts[2], kp1.getPublic()));
    }

    @Test
    void rejectsMalformedToken() {
        KeyPair kp = JwtEdDsaSigner.generateKeyPair();
        assertThrows(IllegalArgumentException.class, () -> JwtEdDsaSigner.verify("only.two", kp.getPublic()));
    }
}
