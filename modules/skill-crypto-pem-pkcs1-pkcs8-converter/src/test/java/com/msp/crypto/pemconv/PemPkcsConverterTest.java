package com.msp.crypto.pemconv;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

import static org.junit.jupiter.api.Assertions.*;

class PemPkcsConverterTest {

    private static KeyPair rsaKeyPair;
    private static KeyPair ecKeyPair;

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator rsaGen = KeyPairGenerator.getInstance("RSA");
        rsaGen.initialize(2048);
        rsaKeyPair = rsaGen.generateKeyPair();

        KeyPairGenerator ecGen = KeyPairGenerator.getInstance("EC");
        ecGen.initialize(256);
        ecKeyPair = ecGen.generateKeyPair();
    }

    @Test
    void privateKeyRoundTripPkcs8ToPkcs1AndBack() throws Exception {
        RSAPrivateKey original = (RSAPrivateKey) rsaKeyPair.getPrivate();

        String pkcs8Pem = PemPkcsConverter.toPkcs8Pem(original);
        assertTrue(pkcs8Pem.startsWith("-----BEGIN PRIVATE KEY-----\n"));

        String pkcs1Pem = PemPkcsConverter.pkcs8PrivatePemToPkcs1Pem(pkcs8Pem);
        assertTrue(pkcs1Pem.startsWith("-----BEGIN RSA PRIVATE KEY-----\n"));

        String backToPkcs8 = PemPkcsConverter.pkcs1PrivatePemToPkcs8Pem(pkcs1Pem);
        assertEquals(pkcs8Pem, backToPkcs8);

        PrivateKey parsedFromPkcs1 = PemPkcsConverter.parsePrivateKey(pkcs1Pem);
        assertArrayEquals(original.getEncoded(), parsedFromPkcs1.getEncoded());

        // Verify cryptographic usability with SHA256withRSA
        byte[] message = "pkcs1-pkcs8-signature-check".getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(parsedFromPkcs1);
        signer.update(message);
        byte[] sig = signer.sign();

        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(rsaKeyPair.getPublic());
        verifier.update(message);
        assertTrue(verifier.verify(sig));
    }

    @Test
    void publicKeyRoundTripSpkiToPkcs1AndBack() throws Exception {
        RSAPublicKey original = (RSAPublicKey) rsaKeyPair.getPublic();

        String spkiPem = PemPkcsConverter.toPkcs8Pem(original);
        assertTrue(spkiPem.startsWith("-----BEGIN PUBLIC KEY-----\n"));

        String pkcs1PubPem = PemPkcsConverter.pkcs8PublicPemToPkcs1Pem(spkiPem);
        assertTrue(pkcs1PubPem.startsWith("-----BEGIN RSA PUBLIC KEY-----\n"));

        String backToSpki = PemPkcsConverter.pkcs1PublicPemToPkcs8Pem(pkcs1PubPem);
        assertEquals(spkiPem, backToSpki);

        PublicKey parsedFromPkcs1 = PemPkcsConverter.parsePublicKey(pkcs1PubPem);
        assertArrayEquals(original.getEncoded(), parsedFromPkcs1.getEncoded());
    }

    @Test
    void directDerWrappingAndUnwrappingPreservesExactBytes() {
        byte[] pkcs8PrivDer = rsaKeyPair.getPrivate().getEncoded();
        byte[] pkcs1PrivDer = PemPkcsConverter.pkcs8PrivateDerToPkcs1Der(pkcs8PrivDer);
        assertTrue(pkcs1PrivDer.length < pkcs8PrivDer.length);
        assertArrayEquals(pkcs8PrivDer, PemPkcsConverter.pkcs1PrivateDerToPkcs8Der(pkcs1PrivDer));

        byte[] spkiPubDer = rsaKeyPair.getPublic().getEncoded();
        byte[] pkcs1PubDer = PemPkcsConverter.pkcs8PublicDerToPkcs1Der(spkiPubDer);
        assertTrue(pkcs1PubDer.length < spkiPubDer.length);
        assertArrayEquals(spkiPubDer, PemPkcsConverter.pkcs1PublicDerToPkcs8Der(pkcs1PubDer));
    }

    @Test
    void rejectsNonRsaKeyWhenConvertingToPkcs1() {
        String ecPrivatePem = PemPkcsConverter.toPkcs8Pem(ecKeyPair.getPrivate());
        assertThrows(IllegalArgumentException.class,
                () -> PemPkcsConverter.pkcs8PrivatePemToPkcs1Pem(ecPrivatePem));

        String ecPublicPem = PemPkcsConverter.toPkcs8Pem(ecKeyPair.getPublic());
        assertThrows(IllegalArgumentException.class,
                () -> PemPkcsConverter.pkcs8PublicPemToPkcs1Pem(ecPublicPem));
    }

    @Test
    void rejectsMismatchedOrMalformedPemInput() {
        String badBoundaries = "-----BEGIN PRIVATE KEY-----\nAAAA\n-----END RSA PRIVATE KEY-----";
        assertThrows(IllegalArgumentException.class, () -> PemBlock.parse(badBoundaries));

        assertThrows(IllegalArgumentException.class, () -> PemBlock.parse("not a pem block"));
        assertThrows(IllegalArgumentException.class, () -> PemBlock.parse("   "));

        String pkcs8Pem = PemPkcsConverter.toPkcs8Pem(rsaKeyPair.getPrivate());
        assertThrows(IllegalArgumentException.class,
                () -> PemPkcsConverter.pkcs1PrivatePemToPkcs8Pem(pkcs8Pem));
    }

    @Test
    void parsePrivateAndPublicKeySupportsEcPkcs8AndSpki() throws Exception {
        String ecPrivPem = PemPkcsConverter.toPkcs8Pem(ecKeyPair.getPrivate());
        String ecPubPem = PemPkcsConverter.toPkcs8Pem(ecKeyPair.getPublic());

        assertArrayEquals(ecKeyPair.getPrivate().getEncoded(),
                PemPkcsConverter.parsePrivateKey(ecPrivPem).getEncoded());
        assertArrayEquals(ecKeyPair.getPublic().getEncoded(),
                PemPkcsConverter.parsePublicKey(ecPubPem).getEncoded());
    }
}
