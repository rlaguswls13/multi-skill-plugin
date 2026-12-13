package com.msp.crypto.x509san;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class X509SanExtractorTest {

    @Test
    void extractsDnsIpUriAndEmailSansFromX509Certificate() throws Exception {
        X509Certificate cert = createSelfSignedCert(
                "gateway.example.com",
                List.of("gateway.example.com", "*.api.example.com"),
                List.of("192.168.1.10", "2001:db8::1"),
                List.of("spiffe://cluster.local/ns/prod/sa/gw"),
                List.of("secops@example.com"));

        ExtractedSans sans = X509SanExtractor.extract(cert);
        assertTrue(sans.hasSanEntries());
        assertEquals(List.of("gateway.example.com", "*.api.example.com"), sans.dnsNames());
        assertEquals(List.of("192.168.1.10", "2001:db8:0:0:0:0:0:1"), sans.ipAddresses());
        assertEquals(List.of("spiffe://cluster.local/ns/prod/sa/gw"), sans.uris());
        assertEquals(List.of("secops@example.com"), sans.emails());
        assertEquals(Optional.of("gateway.example.com"), sans.commonName());
        assertEquals(6, sans.allEntries().size());
    }

    @Test
    void matchesRfc6125WildcardAndIpRulesStrictly() throws Exception {
        X509Certificate cert = createSelfSignedCert(
                "legacy-cn.example.com",
                List.of("*.api.example.com", "exact.example.org"),
                List.of("10.0.0.42", "2001:db8::abcd"),
                List.of(),
                List.of());

        assertTrue(X509SanExtractor.matchesHostname(cert, "v1.api.example.com"));
        assertTrue(X509SanExtractor.matchesHostname(cert, "V1.API.EXAMPLE.COM."));
        assertTrue(X509SanExtractor.matchesHostname(cert, "exact.example.org"));
        assertTrue(X509SanExtractor.matchesHostname(cert, "10.0.0.42"));
        assertTrue(X509SanExtractor.matchesHostname(cert, "2001:db8:0:0:0:0:0:abcd"));

        // RFC 6125 rejections
        assertFalse(X509SanExtractor.matchesHostname(cert, "a.b.api.example.com")); // multi-label wildcard
        assertFalse(X509SanExtractor.matchesHostname(cert, "api.example.com"));     // apex not matched by *
        assertFalse(X509SanExtractor.matchesHostname(cert, "legacy-cn.example.com")); // CN ignored when DNS SAN exists
        assertFalse(X509SanExtractor.matchesHostname(cert, "10.0.0.99"));
    }

    @Test
    void fallsBackToSubjectCnWhenNoSanExtensionPresent() throws Exception {
        X509Certificate cert = createSelfSignedCert(
                "*.internal.example.com", List.of(), List.of(), List.of(), List.of());

        ExtractedSans sans = X509SanExtractor.extract(cert);
        assertFalse(sans.hasSanEntries());
        assertEquals(List.of("*.internal.example.com"), sans.effectiveHostnames());
        assertEquals(1, sans.allEntries().size());
        assertEquals(SanType.CN_FALLBACK, sans.allEntries().get(0).type());

        assertTrue(X509SanExtractor.matchesHostname(cert, "db.internal.example.com"));
        assertFalse(X509SanExtractor.matchesHostname(cert, "a.b.internal.example.com"));
    }

    @Test
    void rejectsIllegalWildcardPatternsPerRfc6125() {
        assertTrue(X509SanExtractor.matchesRfc6125Pattern("*.example.com", "sub.example.com"));
        assertFalse(X509SanExtractor.matchesRfc6125Pattern("*.com", "example.com"));
        assertFalse(X509SanExtractor.matchesRfc6125Pattern("*", "example.com"));
        assertFalse(X509SanExtractor.matchesRfc6125Pattern("*.*.example.com", "a.b.example.com"));
        assertFalse(X509SanExtractor.matchesRfc6125Pattern("a.*.example.com", "a.b.example.com"));
        assertFalse(X509SanExtractor.matchesRfc6125Pattern("f*.example.com", "foo.example.com"));
        assertFalse(X509SanExtractor.matchesRfc6125Pattern("*.example.com", "10.0.0.1"));
        assertFalse(X509SanExtractor.matchesRfc6125Pattern("", "example.com"));
    }

    @Test
    void rejectsNullCertificateAndBlankHostname() throws Exception {
        assertThrows(NullPointerException.class, () -> X509SanExtractor.extract(null));
        X509Certificate cert = createSelfSignedCert("a.example.com", List.of("a.example.com"), List.of(), List.of(), List.of());
        assertFalse(X509SanExtractor.matchesHostname(cert, null));
        assertFalse(X509SanExtractor.matchesHostname(cert, "   "));
    }

    // --- Pure Java DER X.509 v3 test fixture generator ---

    private static X509Certificate createSelfSignedCert(
            String cn, List<String> dns, List<String> ips, List<String> uris, List<String> emails) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();

        byte[] sigAlg = seq(tlv(0x06, new byte[]{0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x04, 0x03, 0x02}));
        byte[] name = seq(tlv(0x31, seq(
                tlv(0x06, new byte[]{0x55, 0x04, 0x03}),
                tlv(0x0C, cn.getBytes(StandardCharsets.UTF_8)))));
        byte[] validity = seq(
                tlv(0x18, "20250101000000Z".getBytes(StandardCharsets.US_ASCII)),
                tlv(0x18, "20350101000000Z".getBytes(StandardCharsets.US_ASCII)));

        ByteArrayOutputStream tbs = new ByteArrayOutputStream();
        tbs.writeBytes(tlv(0xA0, tlv(0x02, BigInteger.TWO.toByteArray())));
        tbs.writeBytes(tlv(0x02, BigInteger.ONE.toByteArray()));
        tbs.writeBytes(sigAlg);
        tbs.writeBytes(name);
        tbs.writeBytes(validity);
        tbs.writeBytes(name);
        tbs.writeBytes(kp.getPublic().getEncoded());

        ByteArrayOutputStream gn = new ByteArrayOutputStream();
        for (String e : emails) gn.writeBytes(tlv(0x81, e.getBytes(StandardCharsets.US_ASCII)));
        for (String d : dns) gn.writeBytes(tlv(0x82, d.getBytes(StandardCharsets.US_ASCII)));
        for (String u : uris) gn.writeBytes(tlv(0x86, u.getBytes(StandardCharsets.US_ASCII)));
        for (String ip : ips) gn.writeBytes(tlv(0x87, InetAddress.getByName(ip).getAddress()));

        if (gn.size() > 0) {
            byte[] sanExt = seq(
                    tlv(0x06, new byte[]{0x55, 0x1d, 0x11}),
                    tlv(0x04, tlv(0x30, gn.toByteArray())));
            tbs.writeBytes(tlv(0xA3, seq(sanExt)));
        }

        byte[] tbsDer = tlv(0x30, tbs.toByteArray());
        Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(kp.getPrivate());
        sig.update(tbsDer);
        byte[] sigBytes = sig.sign();
        byte[] bitString = new byte[sigBytes.length + 1];
        System.arraycopy(sigBytes, 0, bitString, 1, sigBytes.length);

        byte[] certDer = seq(tbsDer, sigAlg, tlv(0x03, bitString));
        return (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(certDer));
    }

    private static byte[] seq(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) out.writeBytes(p);
        return tlv(0x30, out.toByteArray());
    }

    private static byte[] tlv(int tag, byte[] content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length + 5);
        out.write(tag);
        int len = content.length;
        if (len < 128) {
            out.write(len);
        } else if (len <= 0xFF) {
            out.write(0x81);
            out.write(len);
        } else {
            out.write(0x82);
            out.write((len >> 8) & 0xFF);
            out.write(len & 0xFF);
        }
        out.writeBytes(content);
        return out.toByteArray();
    }
}
