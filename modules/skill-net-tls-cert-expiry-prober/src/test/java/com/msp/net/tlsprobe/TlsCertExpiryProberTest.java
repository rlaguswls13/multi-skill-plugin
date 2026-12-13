package com.msp.net.tlsprobe;

import org.junit.jupiter.api.Test;

import javax.net.ssl.HandshakeCompletedListener;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSessionContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.security.auth.x500.X500Principal;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TlsCertExpiryProberTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-06-01T00:00:00Z");

    @Test
    void inspectsValidCertificateWithSansAndFingerprint() {
        X509Certificate cert = new StubX509Certificate(
                "CN=api.example.com, O=Example Inc",
                "CN=Example Intermediate CA, O=Example Inc",
                BigInteger.valueOf(0x1A2B3C),
                FIXED_NOW.minus(30, ChronoUnit.DAYS),
                FIXED_NOW.plus(90, ChronoUnit.DAYS),
                List.of(List.of(2, "api.example.com"), List.of(2, "*.example.com"), List.of(7, "127.0.0.1")),
                "SHA256withRSA",
                "stub-valid-cert-bytes".getBytes(StandardCharsets.UTF_8)
        );

        CertificateInfo info = TlsCertExpiryProber.inspectCertificate(cert, FIXED_NOW, 30);

        assertEquals(ExpiryStatus.VALID, info.status());
        assertEquals(90L, info.daysUntilExpiry());
        assertTrue(info.isValid());
        assertFalse(info.isExpiringSoon());
        assertFalse(info.isExpired());
        assertFalse(info.selfSigned());
        assertEquals("1A2B3C", info.serialHex());
        assertEquals(List.of("DNS:api.example.com", "DNS:*.example.com", "IP:127.0.0.1"), info.subjectAlternativeNames());
        assertEquals(95, info.sha256Fingerprint().length()); // 32 bytes * 2 hex + 31 colons
    }

    @Test
    void detectsExpiringSoonExpiredAndNotYetValidStatuses() {
        X509Certificate expiringSoon = new StubX509Certificate(
                "CN=soon.example.com", "CN=CA", BigInteger.ONE,
                FIXED_NOW.minus(10, ChronoUnit.DAYS), FIXED_NOW.plus(10, ChronoUnit.DAYS),
                List.of(), "SHA256withECDSA", "soon".getBytes(StandardCharsets.UTF_8)
        );
        X509Certificate expired = new StubX509Certificate(
                "CN=old.example.com", "CN=CA", BigInteger.TWO,
                FIXED_NOW.minus(100, ChronoUnit.DAYS), FIXED_NOW.minus(5, ChronoUnit.DAYS),
                List.of(), "SHA256withRSA", "expired".getBytes(StandardCharsets.UTF_8)
        );
        X509Certificate future = new StubX509Certificate(
                "CN=future.example.com", "CN=future.example.com", BigInteger.TEN,
                FIXED_NOW.plus(5, ChronoUnit.DAYS), FIXED_NOW.plus(365, ChronoUnit.DAYS),
                List.of(), "SHA256withRSA", "future".getBytes(StandardCharsets.UTF_8)
        );

        CertificateInfo soonInfo = TlsCertExpiryProber.inspectCertificate(expiringSoon, FIXED_NOW, 30);
        assertEquals(ExpiryStatus.EXPIRING_SOON, soonInfo.status());
        assertEquals(10L, soonInfo.daysUntilExpiry());
        assertTrue(soonInfo.isExpiringSoon());
        assertTrue(soonInfo.isValid());

        CertificateInfo expiredInfo = TlsCertExpiryProber.inspectCertificate(expired, FIXED_NOW, 30);
        assertEquals(ExpiryStatus.EXPIRED, expiredInfo.status());
        assertEquals(-5L, expiredInfo.daysUntilExpiry());
        assertTrue(expiredInfo.isExpired());
        assertFalse(expiredInfo.isValid());

        CertificateInfo futureInfo = TlsCertExpiryProber.inspectCertificate(future, FIXED_NOW, 30);
        assertEquals(ExpiryStatus.NOT_YET_VALID, futureInfo.status());
        assertTrue(futureInfo.selfSigned());
        assertFalse(futureInfo.isValid());
    }

    @Test
    void inspectsMultiCertificateChainAndSession() throws Exception {
        X509Certificate leaf = new StubX509Certificate(
                "CN=service.internal", "CN=Root CA", BigInteger.valueOf(100),
                FIXED_NOW.minus(1, ChronoUnit.DAYS), FIXED_NOW.plus(15, ChronoUnit.DAYS),
                List.of(List.of(2, "service.internal")), "SHA256withECDSA", "leaf".getBytes(StandardCharsets.UTF_8)
        );
        X509Certificate root = new StubX509Certificate(
                "CN=Root CA", "CN=Root CA", BigInteger.valueOf(1),
                FIXED_NOW.minus(365, ChronoUnit.DAYS), FIXED_NOW.plus(3650, ChronoUnit.DAYS),
                List.of(), "SHA256withECDSA", "root".getBytes(StandardCharsets.UTF_8)
        );

        SSLSession session = new StubSSLSession("TLSv1.3", "TLS_AES_256_GCM_SHA384", new Certificate[]{leaf, root});
        TlsCertProbeResult result = TlsCertExpiryProber.inspectSession("service.internal", 8443, session, FIXED_NOW, 30);

        assertEquals("service.internal", result.host());
        assertEquals(8443, result.port());
        assertEquals("TLSv1.3", result.protocol());
        assertEquals("TLS_AES_256_GCM_SHA384", result.cipherSuite());
        assertEquals(2, result.chainLength());
        assertEquals(ExpiryStatus.EXPIRING_SOON, result.status());
        assertEquals(15L, result.daysUntilExpiry());
        assertFalse(result.chain().get(0).selfSigned());
        assertTrue(result.chain().get(1).selfSigned());
    }

    @Test
    void probesLocalLoopbackWithCustomSslSocketFactoryOffline() throws IOException {
        X509Certificate leaf = new StubX509Certificate(
                "CN=localhost", "CN=localhost", BigInteger.valueOf(42),
                FIXED_NOW.minus(5, ChronoUnit.DAYS), FIXED_NOW.plus(60, ChronoUnit.DAYS),
                List.of(List.of(2, "localhost")), "SHA256withRSA", "loopback-cert".getBytes(StandardCharsets.UTF_8)
        );
        SSLSession stubSession = new StubSSLSession("TLSv1.3", "TLS_AES_128_GCM_SHA256", new Certificate[]{leaf});

        try (ServerSocket loopbackServer = new ServerSocket(0, 10, InetAddress.getLoopbackAddress())) {
            int port = loopbackServer.getLocalPort();
            SSLSocketFactory mockFactory = new StubSSLSocketFactory(stubSession);

            TlsCertProbeResult result = TlsCertExpiryProber.probe(
                    "127.0.0.1", port, Duration.ofSeconds(2), 30, mockFactory, FIXED_NOW
            );

            assertEquals("127.0.0.1", result.host());
            assertEquals(port, result.port());
            assertEquals(ExpiryStatus.VALID, result.status());
            assertEquals(60L, result.daysUntilExpiry());
            assertEquals(1, result.chainLength());
        }
    }

    @Test
    void rejectsInvalidArgumentsAndEmptyChains() {
        assertThrows(IllegalArgumentException.class,
                () -> TlsCertExpiryProber.inspectChain(new X509Certificate[0], FIXED_NOW, 30));
        assertThrows(IllegalArgumentException.class,
                () -> TlsCertExpiryProber.probe(" ", 443, Duration.ofSeconds(1), 30));
        assertThrows(IllegalArgumentException.class,
                () -> TlsCertExpiryProber.probe("localhost", 0, Duration.ofSeconds(1), 30));
        assertThrows(IllegalArgumentException.class,
                () -> TlsCertExpiryProber.probe("localhost", 443, Duration.ZERO, 30));
        assertThrows(IllegalArgumentException.class,
                () -> TlsCertExpiryProber.probe("localhost", 443, Duration.ofSeconds(1), -1));

        SSLSession emptySession = new StubSSLSession("TLSv1.3", "TLS_AES_128_GCM_SHA256", new Certificate[0]);
        assertThrows(SSLPeerUnverifiedException.class,
                () -> TlsCertExpiryProber.inspectSession("example.com", 443, emptySession, FIXED_NOW, 30));
    }

    // --- Offline Test Doubles (Zero external network or keytool dependency) ---

    private static final class StubX509Certificate extends X509Certificate {
        private final X500Principal subject;
        private final X500Principal issuer;
        private final BigInteger serial;
        private final Date notBefore;
        private final Date notAfter;
        private final Collection<List<?>> sans;
        private final String sigAlg;
        private final byte[] encoded;

        StubX509Certificate(
                String subjectDn, String issuerDn, BigInteger serial,
                Instant notBefore, Instant notAfter,
                Collection<List<?>> sans, String sigAlg, byte[] encoded
        ) {
            this.subject = new X500Principal(subjectDn);
            this.issuer = new X500Principal(issuerDn);
            this.serial = serial;
            this.notBefore = Date.from(notBefore);
            this.notAfter = Date.from(notAfter);
            this.sans = sans;
            this.sigAlg = sigAlg;
            this.encoded = encoded;
        }

        @Override public X500Principal getSubjectX500Principal() { return subject; }
        @Override public X500Principal getIssuerX500Principal() { return issuer; }
        @Override public BigInteger getSerialNumber() { return serial; }
        @Override public Date getNotBefore() { return notBefore; }
        @Override public Date getNotAfter() { return notAfter; }
        @Override public Collection<List<?>> getSubjectAlternativeNames() { return sans; }
        @Override public String getSigAlgName() { return sigAlg; }
        @Override public byte[] getEncoded() { return encoded.clone(); }

        // Unused abstract methods
        @Override public void checkValidity() {}
        @Override public void checkValidity(Date date) {}
        @Override public int getVersion() { return 3; }
        @Override public Principal getIssuerDN() { return issuer; }
        @Override public Principal getSubjectDN() { return subject; }
        @Override public byte[] getTBSCertificate() { return new byte[0]; }
        @Override public byte[] getSignature() { return new byte[0]; }
        @Override public String getSigAlgOID() { return ""; }
        @Override public byte[] getSigAlgParams() { return new byte[0]; }
        @Override public boolean[] getIssuerUniqueID() { return null; }
        @Override public boolean[] getSubjectUniqueID() { return null; }
        @Override public boolean[] getKeyUsage() { return null; }
        @Override public int getBasicConstraints() { return -1; }
        @Override public void verify(PublicKey key) {}
        @Override public void verify(PublicKey key, String sigProvider) {}
        @Override public String toString() { return subject.getName(); }
        @Override public PublicKey getPublicKey() { return null; }
        @Override public boolean hasUnsupportedCriticalExtension() { return false; }
        @Override public Set<String> getCriticalExtensionOIDs() { return Set.of(); }
        @Override public Set<String> getNonCriticalExtensionOIDs() { return Set.of(); }
        @Override public byte[] getExtensionValue(String oid) { return null; }
    }

    private static final class StubSSLSession implements SSLSession {
        private final String protocol;
        private final String cipherSuite;
        private final Certificate[] peerCerts;

        StubSSLSession(String protocol, String cipherSuite, Certificate[] peerCerts) {
            this.protocol = protocol;
            this.cipherSuite = cipherSuite;
            this.peerCerts = peerCerts;
        }

        @Override public Certificate[] getPeerCertificates() { return peerCerts; }
        @Override public String getProtocol() { return protocol; }
        @Override public String getCipherSuite() { return cipherSuite; }
        @Override public byte[] getId() { return new byte[0]; }
        @Override public SSLSessionContext getSessionContext() { return null; }
        @Override public long getCreationTime() { return 0; }
        @Override public long getLastAccessedTime() { return 0; }
        @Override public void invalidate() {}
        @Override public boolean isValid() { return true; }
        @Override public void putValue(String name, Object value) {}
        @Override public Object getValue(String name) { return null; }
        @Override public void removeValue(String name) {}
        @Override public String[] getValueNames() { return new String[0]; }
        @Override public Certificate[] getLocalCertificates() { return new Certificate[0]; }
        @Override public Principal getPeerPrincipal() { return null; }
        @Override public Principal getLocalPrincipal() { return null; }
        @Override public String getPeerHost() { return "localhost"; }
        @Override public int getPeerPort() { return 443; }
        @Override public int getPacketBufferSize() { return 0; }
        @Override public int getApplicationBufferSize() { return 0; }
    }

    private static final class StubSSLSocketFactory extends SSLSocketFactory {
        private final SSLSession session;

        StubSSLSocketFactory(SSLSession session) {
            this.session = session;
        }

        @Override
        public Socket createSocket() {
            return new StubSSLSocket(session);
        }

        @Override public String[] getDefaultCipherSuites() { return new String[0]; }
        @Override public String[] getSupportedCipherSuites() { return new String[0]; }
        @Override public Socket createSocket(Socket s, String host, int port, boolean autoClose) { return new StubSSLSocket(session); }
        @Override public Socket createSocket(String host, int port) { return new StubSSLSocket(session); }
        @Override public Socket createSocket(String host, int port, InetAddress localHost, int localPort) { return new StubSSLSocket(session); }
        @Override public Socket createSocket(InetAddress host, int port) { return new StubSSLSocket(session); }
        @Override public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) { return new StubSSLSocket(session); }
    }

    private static final class StubSSLSocket extends SSLSocket {
        private final SSLSession session;
        private SSLParameters sslParameters = new SSLParameters();

        StubSSLSocket(SSLSession session) {
            this.session = session;
        }

        @Override
        public void connect(SocketAddress endpoint, int timeout) throws IOException {
            super.connect(endpoint, timeout);
        }

        @Override public void startHandshake() {}
        @Override public SSLSession getSession() { return session; }
        @Override public SSLParameters getSSLParameters() { return sslParameters; }
        @Override public void setSSLParameters(SSLParameters params) { this.sslParameters = params; }
        @Override public String[] getSupportedCipherSuites() { return new String[0]; }
        @Override public String[] getEnabledCipherSuites() { return new String[0]; }
        @Override public void setEnabledCipherSuites(String[] suites) {}
        @Override public String[] getSupportedProtocols() { return new String[0]; }
        @Override public String[] getEnabledProtocols() { return new String[0]; }
        @Override public void setEnabledProtocols(String[] protocols) {}
        @Override public void addHandshakeCompletedListener(HandshakeCompletedListener listener) {}
        @Override public void removeHandshakeCompletedListener(HandshakeCompletedListener listener) {}
        @Override public void setUseClientMode(boolean mode) {}
        @Override public boolean getUseClientMode() { return true; }
        @Override public void setNeedClientAuth(boolean need) {}
        @Override public boolean getNeedClientAuth() { return false; }
        @Override public void setWantClientAuth(boolean want) {}
        @Override public boolean getWantClientAuth() { return false; }
        @Override public void setEnableSessionCreation(boolean flag) {}
        @Override public boolean getEnableSessionCreation() { return true; }
    }
}
