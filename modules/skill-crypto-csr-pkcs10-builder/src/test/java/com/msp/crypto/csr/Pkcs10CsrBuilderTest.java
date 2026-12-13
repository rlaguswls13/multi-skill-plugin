package com.msp.crypto.csr;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Pkcs10CsrBuilderTest {

    @Test
    void buildsAndSelfVerifiesRsaCsrWithAllSubjectFields() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();

        Pkcs10Csr csr = Pkcs10CsrBuilder.builder()
                .commonName("api.example.com")
                .organization("Acme Corp")
                .organizationalUnit("Platform Security")
                .country("US")
                .state("California")
                .locality("San Francisco")
                .build(kp);

        assertEquals("SHA256withRSA", csr.signatureAlgorithm());
        assertTrue(csr.pem().startsWith("-----BEGIN CERTIFICATE REQUEST-----\n"));
        assertTrue(csr.pem().endsWith("-----END CERTIFICATE REQUEST-----\n"));
        assertEquals("C=US, ST=California, L=San Francisco, O=Acme Corp, OU=Platform Security, CN=api.example.com",
                csr.subject().toDnString());
        assertTrue(Pkcs10CsrBuilder.verify(csr.der()));
        assertTrue(Pkcs10CsrBuilder.verifyPem(csr.pem()));
    }

    @Test
    void buildsAndSelfVerifiesEcCsrWithSanDnsAndIpExtensions() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();

        Pkcs10Csr csr = Pkcs10CsrBuilder.builder()
                .commonName("edge.example.com")
                .organization("Edge Ops")
                .country("kr")
                .addSanDns("edge.example.com")
                .addSanDns("*.edge.example.com")
                .addSanIp("10.20.30.40")
                .addSanIp("2001:db8::1")
                .build(kp);

        assertEquals("SHA256withECDSA", csr.signatureAlgorithm());
        assertEquals("KR", csr.subject().country());
        assertEquals(List.of("edge.example.com", "*.edge.example.com"), csr.sanDnsNames());
        assertEquals(List.of("10.20.30.40", "2001:db8::1"), csr.sanIpAddresses());
        assertTrue(Pkcs10CsrBuilder.verify(csr.der()));
        assertTrue(Pkcs10CsrBuilder.verifyPem(csr.pem()));

        // Ensure SAN DNS ASCII bytes are present in DER
        String derLatin1 = new String(csr.der(), StandardCharsets.ISO_8859_1);
        assertTrue(derLatin1.contains("*.edge.example.com"));
    }

    @Test
    void detectsTamperedCsrSignature() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();

        Pkcs10Csr csr = Pkcs10CsrBuilder.builder()
                .commonName("secure.example.com")
                .build(kp);

        byte[] tampered = csr.der();
        tampered[tampered.length - 5] ^= 0xFF;
        assertFalse(Pkcs10CsrBuilder.verify(tampered));
    }

    @Test
    void rejectsInvalidSubjectAndSanInputs() {
        assertThrows(IllegalArgumentException.class, () -> CsrSubject.ofCommonName("  "));
        assertThrows(IllegalArgumentException.class,
                () -> new CsrSubject("a.com", null, null, "USA", null, null));
        assertThrows(IllegalArgumentException.class,
                () -> Pkcs10CsrBuilder.builder().addSanIp("not-an-ip-address"));
        assertThrows(IllegalArgumentException.class,
                () -> Pkcs10CsrBuilder.builder().addSanDns("   "));
    }

    @Test
    void rejectsUnsupportedKeyAlgorithmAndMalformedPem() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
        KeyPair edKp = kpg.generateKeyPair();

        assertThrows(IllegalArgumentException.class, () -> Pkcs10CsrBuilder.builder()
                .commonName("ed.example.com")
                .build(edKp));

        assertFalse(Pkcs10CsrBuilder.verifyPem("-----BEGIN CERTIFICATE-----\nAAAA\n-----END CERTIFICATE-----"));
        assertFalse(Pkcs10CsrBuilder.verify(new byte[]{0x30, 0x00}));
    }
}
