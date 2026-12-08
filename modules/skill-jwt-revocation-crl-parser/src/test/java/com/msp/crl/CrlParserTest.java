package com.msp.crl;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.CRLReason;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CrlParserTest {

    private static KeyPair sharedKeyPair;

    @BeforeAll
    static void initKeyPair() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        sharedKeyPair = kpg.generateKeyPair();
    }

    @Test
    @DisplayName("Parse valid X.509 CRL DER and PEM data and query revocation status")
    void testParseCrlDerAndPem() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair keyPair = kpg.generateKeyPair();

        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant thisUpdate = now.minus(1, ChronoUnit.DAYS);
        Instant nextUpdate = now.plus(7, ChronoUnit.DAYS);

        BigInteger rev1 = new BigInteger("1001");
        BigInteger rev2 = new BigInteger("A5F12", 16);

        var specs = List.of(
                new CrlTestUtil.RevokedCertSpec(rev1, thisUpdate, 1), // KEY_COMPROMISE (1)
                new CrlTestUtil.RevokedCertSpec(rev2, thisUpdate, 4)  // SUPERSEDED (4)
        );

        byte[] derCrl = CrlTestUtil.generateDerCrl(keyPair, "Test CA Authority", thisUpdate, nextUpdate, specs);
        String pemCrl = CrlTestUtil.toPem(derCrl);

        // 1. Test DER parsing
        CrlSnapshot derSnapshot = CrlParser.parse(derCrl);
        assertEquals(2, derSnapshot.revokedCount());
        assertTrue(derSnapshot.getIssuerDN().contains("Test CA Authority"));
        assertEquals("SHA256withRSA", derSnapshot.getSignatureAlgorithm());
        assertFalse(derSnapshot.isExpired(now));

        // Revocation checks
        assertTrue(derSnapshot.isRevoked(rev1));
        assertTrue(derSnapshot.isRevoked("1001")); // decimal/hex check
        assertTrue(derSnapshot.isRevoked(rev2));
        assertTrue(derSnapshot.isRevoked("A5F12"));
        assertTrue(derSnapshot.isRevoked("0xA5F12"));
        assertFalse(derSnapshot.isRevoked(new BigInteger("99999")));
        assertFalse(derSnapshot.isRevoked("FFFF"));

        // Revocation info details
        Optional<RevocationInfo> info1 = derSnapshot.getRevocationInfo(rev1);
        assertTrue(info1.isPresent());
        assertEquals(CRLReason.KEY_COMPROMISE, info1.get().reason());

        Optional<RevocationInfo> info2 = derSnapshot.getRevocationInfo(rev2);
        assertTrue(info2.isPresent());
        assertEquals(CRLReason.SUPERSEDED, info2.get().reason());

        // 2. Test PEM parsing
        CrlSnapshot pemSnapshot = CrlParser.parsePem(pemCrl);
        assertEquals(2, pemSnapshot.revokedCount());
        assertTrue(pemSnapshot.isRevoked(rev1));
        assertTrue(pemSnapshot.isRevoked(rev2));

        // Expiry verification
        assertTrue(pemSnapshot.isExpired(now.plus(10, ChronoUnit.DAYS)));
        assertFalse(pemSnapshot.isExpired(now.plus(2, ChronoUnit.DAYS)));
    }

    @Test
    @DisplayName("Error handling on invalid PEM or corrupt DER data")
    void testErrorHandling() {
        assertThrows(CrlParseException.class, () -> CrlParser.parse(new byte[0]));
        assertThrows(CrlParseException.class, () -> CrlParser.parsePem("NOT_PEM_CONTENT"));
        assertThrows(CrlParseException.class, () -> CrlParser.parse(new byte[]{0x30, 0x05, 0x00, 0x00, 0x00}));
    }

    @Test
    @DisplayName("Parse CRL from InputStream and auto-detect PEM bytes including BEGIN CRL header")
    void testParseFromStreamAndPemAutoDetect() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        BigInteger serial = new BigInteger("2048");
        byte[] der = CrlTestUtil.generateDerCrl(
                sharedKeyPair,
                "Stream CA",
                now.minus(1, ChronoUnit.HOURS),
                now.plus(1, ChronoUnit.DAYS),
                List.of(new CrlTestUtil.RevokedCertSpec(serial, now.minus(30, ChronoUnit.MINUTES), null))
        );

        // InputStream with DER
        CrlSnapshot fromDerStream = CrlParser.parse(new ByteArrayInputStream(der));
        assertEquals(1, fromDerStream.revokedCount());
        assertTrue(fromDerStream.isRevoked(serial));
        assertEquals("UNSPECIFIED", fromDerStream.getRevocationInfo(serial).orElseThrow().reasonDescription());

        // Byte array with PEM (BEGIN CRL variant without X509)
        String pemAlt = CrlTestUtil.toPem(der).replace("X509 CRL", "CRL");
        CrlSnapshot fromPemBytes = CrlParser.parse(pemAlt.getBytes(StandardCharsets.US_ASCII));
        assertEquals(1, fromPemBytes.revokedCount());
        assertTrue(fromPemBytes.isRevoked(serial));
    }

    @Test
    @DisplayName("Empty CRL without nextUpdate reports zero revocations and never expires")
    void testEmptyCrlWithoutNextUpdate() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        byte[] der = CrlTestUtil.generateDerCrl(
                sharedKeyPair,
                "Empty CA",
                now.minus(1, ChronoUnit.DAYS),
                null,
                List.of()
        );

        CrlSnapshot snapshot = CrlParser.parse(der);
        assertEquals(0, snapshot.revokedCount());
        assertNull(snapshot.getNextUpdate());
        assertFalse(snapshot.isExpired(now.plus(365, ChronoUnit.DAYS)));
        assertTrue(snapshot.getCrlNumber().isEmpty());
        assertNotNull(snapshot.getIssuerPrincipal());
        assertNotNull(snapshot.getSigAlgOID());
    }

    @Test
    @DisplayName("Hex serial normalization supports colons, hyphens, leading zeros, and safe null lookups")
    void testHexNormalizationAndSafeLookups() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        BigInteger serial = new BigInteger("0A5F12", 16);
        byte[] der = CrlTestUtil.generateDerCrl(
                sharedKeyPair,
                "Lookup CA",
                now.minus(1, ChronoUnit.HOURS),
                now.plus(1, ChronoUnit.DAYS),
                List.of(new CrlTestUtil.RevokedCertSpec(serial, now, 3))
        );

        CrlSnapshot snapshot = CrlParser.parse(der);
        assertTrue(snapshot.isRevoked("0A:5F:12"));
        assertTrue(snapshot.isRevoked("0a-5f-12"));
        assertTrue(snapshot.isRevoked("0000A5F12"));
        assertTrue(snapshot.isRevoked(serial.toString(10)));

        assertFalse(snapshot.isRevoked((BigInteger) null));
        assertFalse(snapshot.isRevoked((String) null));
        assertFalse(snapshot.isRevoked("   "));
        assertTrue(snapshot.getRevocationInfo((BigInteger) null).isEmpty());
        assertTrue(snapshot.getRevocationInfo("not-a-valid-serial").isEmpty());
        assertEquals("0A5F12", RevocationInfo.formatHex(serial));
    }

    @Test
    @DisplayName("Null arguments and invalid Base64 inside PEM headers throw expected exceptions")
    void testNullArgumentsAndInvalidBase64Pem() {
        assertThrows(NullPointerException.class, () -> CrlParser.parse((byte[]) null));
        assertThrows(NullPointerException.class, () -> CrlParser.parsePem(null));
        assertThrows(NullPointerException.class, () -> CrlParser.parse((InputStream) null));
        assertThrows(NullPointerException.class, () -> CrlParser.fromX509CRL(null));

        String badBase64Pem = "-----BEGIN X509 CRL-----\n@@@NOT_BASE64@@@\n-----END X509 CRL-----";
        assertThrows(CrlParseException.class, () -> CrlParser.parsePem(badBase64Pem));
    }
}
