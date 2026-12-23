package com.msp.crypto.ksinspect;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class KeystoreCertificateInspectorTest {

    private static X509Certificate selfSignedCert(String cn, Instant notBefore, Instant notAfter) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();
        byte[] sigAlg = seq(tlv(0x06, new byte[]{0x2A, (byte) 0x86, 0x48, (byte) 0xCE, 0x3D, 0x04, 0x03, 0x02}));
        byte[] name = seq(tlv(0x31, seq(tlv(0x06, new byte[]{0x55, 0x04, 0x03}), tlv(0x0C, cn.getBytes(StandardCharsets.UTF_8)))));
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyMMddHHmmss'Z'").withZone(ZoneOffset.UTC);
        byte[] validity = seq(
                tlv(0x17, fmt.format(notBefore).getBytes(StandardCharsets.US_ASCII)),
                tlv(0x17, fmt.format(notAfter).getBytes(StandardCharsets.US_ASCII)));
        byte[] tbs = seq(
                tlv(0x02, BigInteger.ONE.toByteArray()),
                sigAlg,
                name,
                validity,
                name,
                kp.getPublic().getEncoded());
        Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(kp.getPrivate());
        sig.update(tbs);
        byte[] s = sig.sign();
        byte[] bits = new byte[s.length + 1];
        System.arraycopy(s, 0, bits, 1, s.length);
        byte[] certDer = seq(tbs, sigAlg, tlv(0x03, bits));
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
        if (len < 128) out.write(len);
        else if (len <= 0xFF) { out.write(0x81); out.write(len); }
        else { out.write(0x82); out.write((len >> 8) & 0xFF); out.write(len & 0xFF); }
        out.writeBytes(content);
        return out.toByteArray();
    }

    @Test
    void detectsHealthyAndExpiringSoonCertificates() throws Exception {
        Instant now = Instant.parse("2026-06-01T00:00:00Z");
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, "pass".toCharArray());
        ks.setCertificateEntry("soon", selfSignedCert("soon.example.com", now.minus(Duration.ofDays(10)), now.plus(Duration.ofDays(10))));
        ks.setCertificateEntry("ok", selfSignedCert("ok.example.com", now.minus(Duration.ofDays(10)), now.plus(Duration.ofDays(180))));

        var entries = KeystoreCertificateInspector.inspect(ks, Duration.ofDays(30), Clock.fixed(now, ZoneOffset.UTC));
        assertEquals(2, entries.size());
        var soon = entries.stream().filter(e -> e.alias().equals("soon")).findFirst().orElseThrow();
        var ok = entries.stream().filter(e -> e.alias().equals("ok")).findFirst().orElseThrow();
        assertTrue(soon.expiringSoon());
        assertFalse(soon.expired());
        assertFalse(ok.expiringSoon());
    }

    @Test
    void detectsExpiredCertificateFromPkcs12Bytes() throws Exception {
        Instant now = Instant.parse("2026-06-01T00:00:00Z");
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, "changeit".toCharArray());
        ks.setCertificateEntry("old", selfSignedCert("old.example.com", now.minus(Duration.ofDays(90)), now.minus(Duration.ofDays(5))));
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ks.store(baos, "changeit".toCharArray());

        var entries = KeystoreCertificateInspector.inspectBytes(
                "PKCS12", baos.toByteArray(), "changeit".toCharArray(), Duration.ofDays(30), Clock.fixed(now, ZoneOffset.UTC));
        assertEquals(1, entries.size());
        assertTrue(entries.get(0).expired());
    }

    @Test
    void returnsEmptyListForEmptyKeystore() throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, "p".toCharArray());
        assertTrue(KeystoreCertificateInspector.inspect(ks, Duration.ofDays(30), Clock.systemUTC()).isEmpty());
    }
}
