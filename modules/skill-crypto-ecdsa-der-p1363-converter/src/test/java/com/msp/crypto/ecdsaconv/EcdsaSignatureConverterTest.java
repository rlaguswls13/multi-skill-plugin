package com.msp.crypto.ecdsaconv;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;

import static org.junit.jupiter.api.Assertions.*;

class EcdsaSignatureConverterTest {

    private static KeyPair genEc(String curve) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(new ECGenParameterSpec(curve));
        return kpg.generateKeyPair();
    }

    @Test
    void convertsRealP256DerToP1363AndBack() throws Exception {
        KeyPair kp = genEc("secp256r1");
        byte[] data = "jwt-header.jwt-payload".getBytes(StandardCharsets.UTF_8);

        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(kp.getPrivate());
        signer.update(data);
        byte[] der = signer.sign();

        byte[] p1363 = EcdsaSignatureConverter.derToP1363(der, EcdsaSignatureConverter.Curve.P256);
        assertEquals(64, p1363.length);

        byte[] restoredDer = EcdsaSignatureConverter.p1363ToDer(p1363);
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(kp.getPublic());
        verifier.update(data);
        assertTrue(verifier.verify(restoredDer));
    }

    @Test
    void convertsRealP384DerToP1363AndBack() throws Exception {
        KeyPair kp = genEc("secp384r1");
        byte[] data = "es384-test".getBytes(StandardCharsets.UTF_8);

        Signature signer = Signature.getInstance("SHA384withECDSA");
        signer.initSign(kp.getPrivate());
        signer.update(data);
        byte[] der = signer.sign();

        byte[] p1363 = EcdsaSignatureConverter.derToP1363(der, EcdsaSignatureConverter.Curve.P384);
        assertEquals(96, p1363.length);

        byte[] restoredDer = EcdsaSignatureConverter.p1363ToDer(p1363);
        Signature verifier = Signature.getInstance("SHA384withECDSA");
        verifier.initVerify(kp.getPublic());
        verifier.update(data);
        assertTrue(verifier.verify(restoredDer));
    }

    @Test
    void convertsRealP521DerWithLongFormSequenceLength() throws Exception {
        KeyPair kp = genEc("secp521r1");
        byte[] data = "es512-test".getBytes(StandardCharsets.UTF_8);

        Signature signer = Signature.getInstance("SHA512withECDSA");
        signer.initSign(kp.getPrivate());
        signer.update(data);
        byte[] der = signer.sign();

        byte[] p1363 = EcdsaSignatureConverter.derToP1363(der, EcdsaSignatureConverter.Curve.P521);
        assertEquals(132, p1363.length);

        byte[] restoredDer = EcdsaSignatureConverter.p1363ToDer(p1363);
        Signature verifier = Signature.getInstance("SHA512withECDSA");
        verifier.initVerify(kp.getPublic());
        verifier.update(data);
        assertTrue(verifier.verify(restoredDer));
    }

    @Test
    void handlesHighBitAndLeadingZeroPaddingInP1363() {
        byte[] p1363 = new byte[64];
        p1363[0] = (byte) 0x80; // requires 0x00 prefix in DER
        p1363[63] = 0x01;       // many leading zeros stripped in DER

        byte[] der = EcdsaSignatureConverter.p1363ToDer(p1363);
        byte[] roundTrip = EcdsaSignatureConverter.derToP1363(der, EcdsaSignatureConverter.Curve.P256);
        assertArrayEquals(p1363, roundTrip);
    }

    @Test
    void rejectsMalformedDerAndOddLengthP1363() {
        assertThrows(IllegalArgumentException.class, () ->
                EcdsaSignatureConverter.derToP1363(new byte[]{0x31, 0x00}, EcdsaSignatureConverter.Curve.P256));
        assertThrows(IllegalArgumentException.class, () ->
                EcdsaSignatureConverter.p1363ToDer(new byte[63]));
    }
}
