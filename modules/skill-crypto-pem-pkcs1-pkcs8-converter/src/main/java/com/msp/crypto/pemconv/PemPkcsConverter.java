package com.msp.crypto.pemconv;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 PEM/DER converter between PKCS#1 ({@code RSA PRIVATE KEY} / {@code RSA PUBLIC KEY})
 * and PKCS#8 / X.509 SPKI ({@code PRIVATE KEY} / {@code PUBLIC KEY}).
 */
public final class PemPkcsConverter {

    public static final String LABEL_RSA_PRIVATE_KEY = "RSA PRIVATE KEY";
    public static final String LABEL_PRIVATE_KEY = "PRIVATE KEY";
    public static final String LABEL_RSA_PUBLIC_KEY = "RSA PUBLIC KEY";
    public static final String LABEL_PUBLIC_KEY = "PUBLIC KEY";

    /**
     * ASN.1 DER AlgorithmIdentifier for rsaEncryption (OID 1.2.840.113549.1.1.1) with NULL params.
     */
    private static final byte[] RSA_ALGORITHM_IDENTIFIER = new byte[]{
            0x30, 0x0d,
            0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x01,
            0x05, 0x00
    };

    private static final byte[] RSA_OID_VALUE = new byte[]{
            0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x01
    };

    private PemPkcsConverter() {
    }

    // -------------------------------------------------------------------------
    // PEM Encode / Decode
    // -------------------------------------------------------------------------

    public static String encodePem(String label, byte[] derBytes) {
        return new PemBlock(label, derBytes).toPem();
    }

    public static PemBlock decodePem(String pem) {
        return PemBlock.parse(pem);
    }

    // -------------------------------------------------------------------------
    // DER Conversions: PKCS#1 <-> PKCS#8 (Private) & X.509 SPKI (Public)
    // -------------------------------------------------------------------------

    /**
     * Wraps a PKCS#1 {@code RSAPrivateKey} DER structure into a PKCS#8 {@code PrivateKeyInfo} DER.
     */
    public static byte[] pkcs1PrivateDerToPkcs8Der(byte[] pkcs1Der) {
        validatePkcs1PrivateKeyDer(pkcs1Der);
        return Asn1Der.encodeSequence(
                Asn1Der.encodeZeroInteger(),
                RSA_ALGORITHM_IDENTIFIER,
                Asn1Der.encodeOctetString(pkcs1Der));
    }

    /**
     * Unwraps a PKCS#8 {@code PrivateKeyInfo} DER structure for RSA into a PKCS#1 {@code RSAPrivateKey} DER.
     */
    public static byte[] pkcs8PrivateDerToPkcs1Der(byte[] pkcs8Der) {
        Asn1Der.DerElement root = Asn1Der.readSingleRoot(pkcs8Der, Asn1Der.TAG_SEQUENCE);
        byte[] seq = root.value();

        Asn1Der.DerElement version = Asn1Der.readTlv(seq, 0);
        if (version.tag() != Asn1Der.TAG_INTEGER || version.value().length != 1 || version.value()[0] != 0) {
            throw new IllegalArgumentException("Unsupported PKCS#8 PrivateKeyInfo version");
        }

        Asn1Der.DerElement algId = Asn1Der.readTlv(seq, version.nextOffset());
        verifyRsaAlgorithmIdentifier(algId);

        Asn1Der.DerElement privateKeyOctets = Asn1Der.readTlv(seq, algId.nextOffset());
        if (privateKeyOctets.tag() != Asn1Der.TAG_OCTET_STRING) {
            throw new IllegalArgumentException("Expected OCTET STRING for PKCS#8 privateKey");
        }

        byte[] pkcs1 = privateKeyOctets.value();
        validatePkcs1PrivateKeyDer(pkcs1);
        return pkcs1;
    }

    /**
     * Wraps a PKCS#1 {@code RSAPublicKey} DER structure into an X.509 {@code SubjectPublicKeyInfo} DER.
     */
    public static byte[] pkcs1PublicDerToPkcs8Der(byte[] pkcs1PublicDer) {
        validatePkcs1PublicKeyDer(pkcs1PublicDer);
        return Asn1Der.encodeSequence(
                RSA_ALGORITHM_IDENTIFIER,
                Asn1Der.encodeBitString(pkcs1PublicDer));
    }

    /**
     * Unwraps an X.509 {@code SubjectPublicKeyInfo} DER structure for RSA into a PKCS#1 {@code RSAPublicKey} DER.
     */
    public static byte[] pkcs8PublicDerToPkcs1Der(byte[] spkiDer) {
        Asn1Der.DerElement root = Asn1Der.readSingleRoot(spkiDer, Asn1Der.TAG_SEQUENCE);
        byte[] seq = root.value();

        Asn1Der.DerElement algId = Asn1Der.readTlv(seq, 0);
        verifyRsaAlgorithmIdentifier(algId);

        Asn1Der.DerElement bitString = Asn1Der.readTlv(seq, algId.nextOffset());
        if (bitString.tag() != Asn1Der.TAG_BIT_STRING || bitString.value().length < 2) {
            throw new IllegalArgumentException("Expected BIT STRING for SubjectPublicKeyInfo");
        }
        if (bitString.value()[0] != 0x00) {
            throw new IllegalArgumentException("Non-zero unused bits in SubjectPublicKeyInfo BIT STRING");
        }
        if (bitString.nextOffset() != seq.length) {
            throw new IllegalArgumentException("Trailing elements in SubjectPublicKeyInfo");
        }

        byte[] pkcs1Pub = Arrays.copyOfRange(bitString.value(), 1, bitString.value().length);
        validatePkcs1PublicKeyDer(pkcs1Pub);
        return pkcs1Pub;
    }

    // -------------------------------------------------------------------------
    // PEM-to-PEM Conversions
    // -------------------------------------------------------------------------

    public static String pkcs1PrivatePemToPkcs8Pem(String pkcs1Pem) {
        PemBlock block = PemBlock.parse(pkcs1Pem);
        if (!LABEL_RSA_PRIVATE_KEY.equals(block.label())) {
            throw new IllegalArgumentException(
                    "Expected PEM label '" + LABEL_RSA_PRIVATE_KEY + "' but got '" + block.label() + "'");
        }
        return encodePem(LABEL_PRIVATE_KEY, pkcs1PrivateDerToPkcs8Der(block.derBytes()));
    }

    public static String pkcs8PrivatePemToPkcs1Pem(String pkcs8Pem) {
        PemBlock block = PemBlock.parse(pkcs8Pem);
        if (!LABEL_PRIVATE_KEY.equals(block.label())) {
            throw new IllegalArgumentException(
                    "Expected PEM label '" + LABEL_PRIVATE_KEY + "' but got '" + block.label() + "'");
        }
        return encodePem(LABEL_RSA_PRIVATE_KEY, pkcs8PrivateDerToPkcs1Der(block.derBytes()));
    }

    public static String pkcs1PublicPemToPkcs8Pem(String pkcs1PublicPem) {
        PemBlock block = PemBlock.parse(pkcs1PublicPem);
        if (!LABEL_RSA_PUBLIC_KEY.equals(block.label())) {
            throw new IllegalArgumentException(
                    "Expected PEM label '" + LABEL_RSA_PUBLIC_KEY + "' but got '" + block.label() + "'");
        }
        return encodePem(LABEL_PUBLIC_KEY, pkcs1PublicDerToPkcs8Der(block.derBytes()));
    }

    public static String pkcs8PublicPemToPkcs1Pem(String spkiPem) {
        PemBlock block = PemBlock.parse(spkiPem);
        if (!LABEL_PUBLIC_KEY.equals(block.label())) {
            throw new IllegalArgumentException(
                    "Expected PEM label '" + LABEL_PUBLIC_KEY + "' but got '" + block.label() + "'");
        }
        return encodePem(LABEL_RSA_PUBLIC_KEY, pkcs8PublicDerToPkcs1Der(block.derBytes()));
    }

    // -------------------------------------------------------------------------
    // Java KeyFactory Interop
    // -------------------------------------------------------------------------

    public static String toPkcs1Pem(RSAPrivateKey privateKey) {
        Objects.requireNonNull(privateKey, "privateKey must not be null");
        byte[] pkcs1Der = pkcs8PrivateDerToPkcs1Der(privateKey.getEncoded());
        return encodePem(LABEL_RSA_PRIVATE_KEY, pkcs1Der);
    }

    public static String toPkcs8Pem(PrivateKey privateKey) {
        Objects.requireNonNull(privateKey, "privateKey must not be null");
        return encodePem(LABEL_PRIVATE_KEY, privateKey.getEncoded());
    }

    public static String toPkcs1Pem(RSAPublicKey publicKey) {
        Objects.requireNonNull(publicKey, "publicKey must not be null");
        byte[] pkcs1Der = pkcs8PublicDerToPkcs1Der(publicKey.getEncoded());
        return encodePem(LABEL_RSA_PUBLIC_KEY, pkcs1Der);
    }

    public static String toPkcs8Pem(PublicKey publicKey) {
        Objects.requireNonNull(publicKey, "publicKey must not be null");
        return encodePem(LABEL_PUBLIC_KEY, publicKey.getEncoded());
    }

    /**
     * Parses either a PKCS#1 ({@code RSA PRIVATE KEY}) or PKCS#8 ({@code PRIVATE KEY}) PEM into a {@link PrivateKey}.
     */
    public static PrivateKey parsePrivateKey(String pem) throws GeneralSecurityException {
        PemBlock block = PemBlock.parse(pem);
        if (LABEL_RSA_PRIVATE_KEY.equals(block.label())) {
            byte[] pkcs8 = pkcs1PrivateDerToPkcs8Der(block.derBytes());
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
        }
        if (LABEL_PRIVATE_KEY.equals(block.label())) {
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(block.derBytes());
            for (String alg : new String[]{"RSA", "EC", "Ed25519"}) {
                try {
                    return KeyFactory.getInstance(alg).generatePrivate(spec);
                } catch (GeneralSecurityException ignored) {
                    // Try next algorithm
                }
            }
            throw new GeneralSecurityException("Unsupported PKCS#8 private key algorithm");
        }
        throw new IllegalArgumentException("Unsupported private key PEM label: " + block.label());
    }

    /**
     * Parses either a PKCS#1 ({@code RSA PUBLIC KEY}) or X.509 SPKI ({@code PUBLIC KEY}) PEM into a {@link PublicKey}.
     */
    public static PublicKey parsePublicKey(String pem) throws GeneralSecurityException {
        PemBlock block = PemBlock.parse(pem);
        if (LABEL_RSA_PUBLIC_KEY.equals(block.label())) {
            byte[] spki = pkcs1PublicDerToPkcs8Der(block.derBytes());
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(spki));
        }
        if (LABEL_PUBLIC_KEY.equals(block.label())) {
            X509EncodedKeySpec spec = new X509EncodedKeySpec(block.derBytes());
            for (String alg : new String[]{"RSA", "EC", "Ed25519"}) {
                try {
                    return KeyFactory.getInstance(alg).generatePublic(spec);
                } catch (GeneralSecurityException ignored) {
                    // Try next algorithm
                }
            }
            throw new GeneralSecurityException("Unsupported SPKI public key algorithm");
        }
        throw new IllegalArgumentException("Unsupported public key PEM label: " + block.label());
    }

    // -------------------------------------------------------------------------
    // Internal Validation Helpers
    // -------------------------------------------------------------------------

    private static void verifyRsaAlgorithmIdentifier(Asn1Der.DerElement algId) {
        if (algId.tag() != Asn1Der.TAG_SEQUENCE) {
            throw new IllegalArgumentException("Expected SEQUENCE for AlgorithmIdentifier");
        }
        Asn1Der.DerElement oid = Asn1Der.readTlv(algId.value(), 0);
        if (oid.tag() != Asn1Der.TAG_OID || !Arrays.equals(oid.value(), RSA_OID_VALUE)) {
            throw new IllegalArgumentException("Key is not an RSA key (OID != 1.2.840.113549.1.1.1)");
        }
    }

    private static void validatePkcs1PrivateKeyDer(byte[] der) {
        Asn1Der.DerElement root = Asn1Der.readSingleRoot(der, Asn1Der.TAG_SEQUENCE);
        byte[] seq = root.value();
        int offset = 0;
        int integerCount = 0;
        while (offset < seq.length && integerCount < 9) {
            Asn1Der.DerElement el = Asn1Der.readTlv(seq, offset);
            if (el.tag() != Asn1Der.TAG_INTEGER) {
                throw new IllegalArgumentException(
                        "Invalid PKCS#1 RSAPrivateKey: element " + integerCount + " is not INTEGER");
            }
            offset = el.nextOffset();
            integerCount++;
        }
        if (integerCount < 9) {
            throw new IllegalArgumentException(
                    "Invalid PKCS#1 RSAPrivateKey: expected at least 9 INTEGER fields, got " + integerCount);
        }
    }

    private static void validatePkcs1PublicKeyDer(byte[] der) {
        Asn1Der.DerElement root = Asn1Der.readSingleRoot(der, Asn1Der.TAG_SEQUENCE);
        byte[] seq = root.value();
        Asn1Der.DerElement modulus = Asn1Der.readTlv(seq, 0);
        Asn1Der.DerElement exponent = Asn1Der.readTlv(seq, modulus.nextOffset());
        if (modulus.tag() != Asn1Der.TAG_INTEGER || exponent.tag() != Asn1Der.TAG_INTEGER) {
            throw new IllegalArgumentException("Invalid PKCS#1 RSAPublicKey: expected two INTEGERs (n, e)");
        }
        if (exponent.nextOffset() != seq.length) {
            throw new IllegalArgumentException("Invalid PKCS#1 RSAPublicKey: unexpected trailing elements");
        }
    }
}
