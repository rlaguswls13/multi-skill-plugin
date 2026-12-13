package com.msp.crypto.x509chain;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java DER X.509 v3 certificate generator for unit tests (zero external dependencies).
 */
final class TestX509CertGenerator {

    private static final DateTimeFormatter GEN_TIME =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss'Z'").withZone(ZoneOffset.UTC);

    // sha256WithRSAEncryption: 1.2.840.113549.1.1.11
    private static final byte[] ALG_SHA256_RSA = seq(
            tlv(0x06, new byte[]{0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x0b}),
            new byte[]{0x05, 0x00});

    // ecdsa-with-SHA256: 1.2.840.10045.4.3.2
    private static final byte[] ALG_SHA256_ECDSA = seq(
            tlv(0x06, new byte[]{0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x04, 0x03, 0x02}));

    static X509Certificate issue(
            String subjectCn,
            KeyPair subjectKp,
            String issuerCn,
            PrivateKey issuerKey,
            BigInteger serial,
            Instant notBefore,
            Instant notAfter,
            boolean isCa,
            Integer pathLen,
            List<String> sanDns,
            List<String> sanIps) throws Exception {

        boolean ec = "EC".equalsIgnoreCase(issuerKey.getAlgorithm());
        byte[] sigAlgDer = ec ? ALG_SHA256_ECDSA : ALG_SHA256_RSA;
        String jcaAlg = ec ? "SHA256withECDSA" : "SHA256withRSA";

        List<byte[]> extensions = new ArrayList<>();
        // BasicConstraints (OID 2.5.29.19 = 55 1d 13)
        if (isCa) {
            byte[] bcValue = pathLen == null
                    ? seq(new byte[]{0x01, 0x01, (byte) 0xFF})
                    : seq(new byte[]{0x01, 0x01, (byte) 0xFF}, intDer(BigInteger.valueOf(pathLen)));
            extensions.add(seq(
                    tlv(0x06, new byte[]{0x55, 0x1d, 0x13}),
                    new byte[]{0x01, 0x01, (byte) 0xFF}, // critical = TRUE
                    tlv(0x04, bcValue)));
        }

        // SubjectAlternativeName (OID 2.5.29.17 = 55 1d 11)
        if ((sanDns != null && !sanDns.isEmpty()) || (sanIps != null && !sanIps.isEmpty())) {
            ByteArrayOutputStream gn = new ByteArrayOutputStream();
            if (sanDns != null) {
                for (String dns : sanDns) {
                    gn.writeBytes(tlv(0x82, dns.getBytes(StandardCharsets.US_ASCII)));
                }
            }
            if (sanIps != null) {
                for (String ip : sanIps) {
                    gn.writeBytes(tlv(0x87, InetAddress.getByName(ip).getAddress()));
                }
            }
            extensions.add(seq(
                    tlv(0x06, new byte[]{0x55, 0x1d, 0x11}),
                    tlv(0x04, tlv(0x30, gn.toByteArray()))));
        }

        List<byte[]> tbsParts = new ArrayList<>();
        tbsParts.add(tlv(0xA0, intDer(BigInteger.valueOf(2)))); // v3
        tbsParts.add(intDer(serial));
        tbsParts.add(sigAlgDer);
        tbsParts.add(cnName(issuerCn));
        tbsParts.add(seq(
                tlv(0x18, GEN_TIME.format(notBefore).getBytes(StandardCharsets.US_ASCII)),
                tlv(0x18, GEN_TIME.format(notAfter).getBytes(StandardCharsets.US_ASCII))));
        tbsParts.add(cnName(subjectCn));
        tbsParts.add(subjectKp.getPublic().getEncoded());
        if (!extensions.isEmpty()) {
            tbsParts.add(tlv(0xA3, seq(extensions.toArray(byte[][]::new))));
        }

        byte[] tbs = seq(tbsParts.toArray(byte[][]::new));
        Signature sig = Signature.getInstance(jcaAlg);
        sig.initSign(issuerKey);
        sig.update(tbs);
        byte[] sigBytes = sig.sign();

        byte[] bitStringVal = new byte[sigBytes.length + 1];
        System.arraycopy(sigBytes, 0, bitStringVal, 1, sigBytes.length);

        byte[] certDer = seq(tbs, sigAlgDer, tlv(0x03, bitStringVal));
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        return (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(certDer));
    }

    private static byte[] cnName(String cn) {
        byte[] atv = seq(
                tlv(0x06, new byte[]{0x55, 0x04, 0x03}),
                tlv(0x0C, cn.getBytes(StandardCharsets.UTF_8)));
        return seq(tlv(0x31, atv));
    }

    private static byte[] intDer(BigInteger v) {
        return tlv(0x02, v.toByteArray());
    }

    private static byte[] seq(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) {
            out.writeBytes(p);
        }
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
