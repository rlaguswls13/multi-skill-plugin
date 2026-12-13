package com.msp.crypto.csr;

import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 2986 PKCS#10 Certificate Signing Request (CSR) builder and self-verifier.
 * Supports RSA ({@code SHA256withRSA}) and EC ({@code SHA256withECDSA}) key pairs and optional
 * Subject Alternative Name (SAN) DNS and IP extensions.
 */
public final class Pkcs10CsrBuilder {

    public static final String PEM_LABEL = "CERTIFICATE REQUEST";

    // X.500 Attribute OIDs
    private static final byte[] OID_CN = new byte[]{0x55, 0x04, 0x03};
    private static final byte[] OID_C = new byte[]{0x55, 0x04, 0x06};
    private static final byte[] OID_L = new byte[]{0x55, 0x04, 0x07};
    private static final byte[] OID_ST = new byte[]{0x55, 0x04, 0x08};
    private static final byte[] OID_O = new byte[]{0x55, 0x04, 0x0A};
    private static final byte[] OID_OU = new byte[]{0x55, 0x04, 0x0B};

    // PKCS#9 extensionRequest: 1.2.840.113549.1.9.14
    private static final byte[] OID_EXTENSION_REQUEST = new byte[]{
            0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x09, 0x0e
    };

    // X.509 subjectAltName: 2.5.29.17
    private static final byte[] OID_SUBJECT_ALT_NAME = new byte[]{0x55, 0x1d, 0x11};

    // Signature Algorithm OIDs
    // sha256WithRSAEncryption: 1.2.840.113549.1.1.11
    private static final byte[] OID_SHA256_WITH_RSA = new byte[]{
            0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x0b
    };
    // ecdsa-with-SHA256: 1.2.840.10045.4.3.2
    private static final byte[] OID_SHA256_WITH_ECDSA = new byte[]{
            0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x04, 0x03, 0x02
    };

    private static final Pattern CSR_PEM_PATTERN = Pattern.compile(
            "-----BEGIN (?:NEW )?CERTIFICATE REQUEST-----\\s*([A-Za-z0-9+/=\\r\\n\\s]+?)\\s*-----END (?:NEW )?CERTIFICATE REQUEST-----");

    private String commonName;
    private String organization;
    private String organizationalUnit;
    private String country;
    private String locality;
    private String state;
    private final List<String> sanDnsNames = new ArrayList<>();
    private final List<String> sanIpAddresses = new ArrayList<>();

    public static Pkcs10CsrBuilder builder() {
        return new Pkcs10CsrBuilder();
    }

    public Pkcs10CsrBuilder subject(CsrSubject subject) {
        Objects.requireNonNull(subject, "subject must not be null");
        this.commonName = subject.commonName();
        this.organization = subject.organization();
        this.organizationalUnit = subject.organizationalUnit();
        this.country = subject.country();
        this.locality = subject.locality();
        this.state = subject.state();
        return this;
    }

    public Pkcs10CsrBuilder commonName(String commonName) {
        this.commonName = commonName;
        return this;
    }

    public Pkcs10CsrBuilder organization(String organization) {
        this.organization = organization;
        return this;
    }

    public Pkcs10CsrBuilder organizationalUnit(String organizationalUnit) {
        this.organizationalUnit = organizationalUnit;
        return this;
    }

    public Pkcs10CsrBuilder country(String country) {
        this.country = country;
        return this;
    }

    public Pkcs10CsrBuilder locality(String locality) {
        this.locality = locality;
        return this;
    }

    public Pkcs10CsrBuilder state(String state) {
        this.state = state;
        return this;
    }

    public Pkcs10CsrBuilder addSanDns(String dnsName) {
        if (dnsName == null || dnsName.isBlank()) {
            throw new IllegalArgumentException("SAN DNS name must not be blank");
        }
        String trimmed = dnsName.trim();
        if (!trimmed.chars().allMatch(c -> c >= 0x21 && c <= 0x7E)) {
            throw new IllegalArgumentException("SAN DNS name must be ASCII: " + dnsName);
        }
        this.sanDnsNames.add(trimmed);
        return this;
    }

    public Pkcs10CsrBuilder addSanIp(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            throw new IllegalArgumentException("SAN IP address must not be blank");
        }
        validateAndParseIp(ipAddress.trim());
        this.sanIpAddresses.add(ipAddress.trim());
        return this;
    }

    /**
     * Builds and signs the PKCS#10 CSR using the supplied RSA or EC {@link KeyPair}.
     */
    public Pkcs10Csr build(KeyPair keyPair) throws GeneralSecurityException {
        Objects.requireNonNull(keyPair, "keyPair must not be null");
        PublicKey publicKey = Objects.requireNonNull(keyPair.getPublic(), "publicKey must not be null");
        PrivateKey privateKey = Objects.requireNonNull(keyPair.getPrivate(), "privateKey must not be null");

        CsrSubject subject = new CsrSubject(commonName, organization, organizationalUnit, country, locality, state);

        String sigAlg;
        byte[] sigAlgDer;
        String keyAlg = privateKey.getAlgorithm().toUpperCase();
        if ("RSA".equals(keyAlg)) {
            sigAlg = "SHA256withRSA";
            sigAlgDer = CsrAsn1Der.encodeSequence(
                    CsrAsn1Der.encodeOid(OID_SHA256_WITH_RSA),
                    CsrAsn1Der.encodeNull());
        } else if ("EC".equals(keyAlg) || "ECDSA".equals(keyAlg)) {
            sigAlg = "SHA256withECDSA";
            sigAlgDer = CsrAsn1Der.encodeSequence(
                    CsrAsn1Der.encodeOid(OID_SHA256_WITH_ECDSA));
        } else {
            throw new IllegalArgumentException("Unsupported key algorithm for CSR: " + privateKey.getAlgorithm());
        }

        byte[] subjectDer = encodeSubjectName(subject);
        byte[] spkiDer = publicKey.getEncoded();
        byte[] attributesDer = encodeAttributes(sanDnsNames, sanIpAddresses);

        byte[] certRequestInfo = CsrAsn1Der.encodeSequence(
                CsrAsn1Der.encodeZeroInteger(),
                subjectDer,
                spkiDer,
                attributesDer);

        Signature signature = Signature.getInstance(sigAlg);
        signature.initSign(privateKey);
        signature.update(certRequestInfo);
        byte[] sigBytes = signature.sign();

        byte[] csrDer = CsrAsn1Der.encodeSequence(
                certRequestInfo,
                sigAlgDer,
                CsrAsn1Der.encodeBitString(sigBytes));

        String pem = toPem(csrDer);
        return new Pkcs10Csr(csrDer, pem, sigAlg, subject, sanDnsNames, sanIpAddresses);
    }

    /**
     * Self-verifies the cryptographic signature of a PKCS#10 CSR in DER format.
     */
    public static boolean verify(byte[] csrDer) {
        if (csrDer == null || csrDer.length == 0) {
            return false;
        }
        try {
            CsrAsn1Der.DerElement root = CsrAsn1Der.readTlv(csrDer, 0);
            if (root.tag() != CsrAsn1Der.TAG_SEQUENCE || root.nextOffset() != csrDer.length) {
                return false;
            }
            byte[] outerSeq = root.value();

            CsrAsn1Der.DerElement certRequestInfo = CsrAsn1Der.readTlv(outerSeq, 0);
            if (certRequestInfo.tag() != CsrAsn1Der.TAG_SEQUENCE) {
                return false;
            }
            CsrAsn1Der.DerElement sigAlgSeq = CsrAsn1Der.readTlv(outerSeq, certRequestInfo.nextOffset());
            if (sigAlgSeq.tag() != CsrAsn1Der.TAG_SEQUENCE) {
                return false;
            }
            CsrAsn1Der.DerElement sigBitString = CsrAsn1Der.readTlv(outerSeq, sigAlgSeq.nextOffset());
            if (sigBitString.tag() != CsrAsn1Der.TAG_BIT_STRING
                    || sigBitString.value().length < 2
                    || sigBitString.value()[0] != 0x00
                    || sigBitString.nextOffset() != outerSeq.length) {
                return false;
            }

            // Parse CertificationRequestInfo: version, subject, subjectPKInfo, attributes
            byte[] criBody = certRequestInfo.value();
            CsrAsn1Der.DerElement version = CsrAsn1Der.readTlv(criBody, 0);
            CsrAsn1Der.DerElement subject = CsrAsn1Der.readTlv(criBody, version.nextOffset());
            CsrAsn1Der.DerElement spki = CsrAsn1Der.readTlv(criBody, subject.nextOffset());

            // Resolve signature algorithm from OID
            CsrAsn1Der.DerElement sigAlgOid = CsrAsn1Der.readTlv(sigAlgSeq.value(), 0);
            if (sigAlgOid.tag() != CsrAsn1Der.TAG_OID) {
                return false;
            }
            String jcaSigAlg;
            String keyAlg;
            if (Arrays.equals(sigAlgOid.value(), OID_SHA256_WITH_RSA)) {
                jcaSigAlg = "SHA256withRSA";
                keyAlg = "RSA";
            } else if (Arrays.equals(sigAlgOid.value(), OID_SHA256_WITH_ECDSA)) {
                jcaSigAlg = "SHA256withECDSA";
                keyAlg = "EC";
            } else {
                return false;
            }

            PublicKey publicKey = KeyFactory.getInstance(keyAlg)
                    .generatePublic(new X509EncodedKeySpec(spki.rawTlv()));

            byte[] signatureBytes = Arrays.copyOfRange(sigBitString.value(), 1, sigBitString.value().length);
            Signature verifier = Signature.getInstance(jcaSigAlg);
            verifier.initVerify(publicKey);
            verifier.update(certRequestInfo.rawTlv());
            return verifier.verify(signatureBytes);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Self-verifies the cryptographic signature of a PEM-encoded PKCS#10 CSR.
     */
    public static boolean verifyPem(String csrPem) {
        try {
            return verify(parsePem(csrPem));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Decodes a PEM-encoded CSR ({@code -----BEGIN CERTIFICATE REQUEST-----}) into raw DER bytes.
     */
    public static byte[] parsePem(String csrPem) {
        if (csrPem == null || csrPem.isBlank()) {
            throw new IllegalArgumentException("CSR PEM must not be null or blank");
        }
        Matcher m = CSR_PEM_PATTERN.matcher(csrPem.trim());
        if (!m.find()) {
            throw new IllegalArgumentException("Invalid CSR PEM boundaries");
        }
        return Base64.getDecoder().decode(m.group(1).replaceAll("\\s+", ""));
    }

    private static String toPem(byte[] der) {
        String b64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der);
        return "-----BEGIN " + PEM_LABEL + "-----\n" + b64 + "\n-----END " + PEM_LABEL + "-----\n";
    }

    private static byte[] encodeSubjectName(CsrSubject subject) {
        List<byte[]> rdns = new ArrayList<>();
        if (subject.country() != null) {
            rdns.add(encodeRdn(OID_C, CsrAsn1Der.encodePrintableString(subject.country())));
        }
        if (subject.state() != null) {
            rdns.add(encodeRdn(OID_ST, CsrAsn1Der.encodeUtf8String(subject.state())));
        }
        if (subject.locality() != null) {
            rdns.add(encodeRdn(OID_L, CsrAsn1Der.encodeUtf8String(subject.locality())));
        }
        if (subject.organization() != null) {
            rdns.add(encodeRdn(OID_O, CsrAsn1Der.encodeUtf8String(subject.organization())));
        }
        if (subject.organizationalUnit() != null) {
            rdns.add(encodeRdn(OID_OU, CsrAsn1Der.encodeUtf8String(subject.organizationalUnit())));
        }
        rdns.add(encodeRdn(OID_CN, CsrAsn1Der.encodeUtf8String(subject.commonName())));
        return CsrAsn1Der.encodeSequence(rdns.toArray(byte[][]::new));
    }

    private static byte[] encodeRdn(byte[] oid, byte[] encodedValue) {
        byte[] atv = CsrAsn1Der.encodeSequence(CsrAsn1Der.encodeOid(oid), encodedValue);
        return CsrAsn1Der.encodeSet(atv);
    }

    private static byte[] encodeAttributes(List<String> dnsNames, List<String> ipAddresses) {
        if (dnsNames.isEmpty() && ipAddresses.isEmpty()) {
            return CsrAsn1Der.encodeTlv(CsrAsn1Der.TAG_CONTEXT_0_CONSTRUCTED, new byte[0]);
        }
        ByteArrayOutputStream generalNamesBody = new ByteArrayOutputStream();
        for (String dns : dnsNames) {
            generalNamesBody.writeBytes(
                    CsrAsn1Der.encodeTlv(CsrAsn1Der.TAG_SAN_DNS, dns.getBytes(StandardCharsets.US_ASCII)));
        }
        for (String ip : ipAddresses) {
            byte[] ipBytes = validateAndParseIp(ip);
            generalNamesBody.writeBytes(CsrAsn1Der.encodeTlv(CsrAsn1Der.TAG_SAN_IP, ipBytes));
        }
        byte[] generalNames = CsrAsn1Der.encodeTlv(CsrAsn1Der.TAG_SEQUENCE, generalNamesBody.toByteArray());
        byte[] sanExtension = CsrAsn1Der.encodeSequence(
                CsrAsn1Der.encodeOid(OID_SUBJECT_ALT_NAME),
                CsrAsn1Der.encodeOctetString(generalNames));
        byte[] extensionsSeq = CsrAsn1Der.encodeSequence(sanExtension);
        byte[] extReqAttr = CsrAsn1Der.encodeSequence(
                CsrAsn1Der.encodeOid(OID_EXTENSION_REQUEST),
                CsrAsn1Der.encodeSet(extensionsSeq));
        return CsrAsn1Der.encodeTlv(CsrAsn1Der.TAG_CONTEXT_0_CONSTRUCTED, extReqAttr);
    }

    private static byte[] validateAndParseIp(String ip) {
        if (!ip.matches("^[0-9a-fA-F.:]+$")) {
            throw new IllegalArgumentException("Invalid IP literal for SAN: " + ip);
        }
        try {
            byte[] addr = InetAddress.getByName(ip).getAddress();
            if (addr.length != 4 && addr.length != 16) {
                throw new IllegalArgumentException("Unsupported IP address byte length: " + addr.length);
            }
            return addr;
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Invalid IP literal for SAN: " + ip, e);
        }
    }
}
