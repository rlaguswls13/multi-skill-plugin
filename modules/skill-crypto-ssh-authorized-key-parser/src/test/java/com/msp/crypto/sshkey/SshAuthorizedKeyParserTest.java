package com.msp.crypto.sshkey;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.EdECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SshAuthorizedKeyParserTest {

    @Test
    void parsesAndConvertsRsaKeyWithCryptographicVerification() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();

        String line = SshAuthorizedKeyParser.formatPublicKey(kp.getPublic(), "deploy@prod-server");
        SshAuthorizedKey parsed = SshAuthorizedKeyParser.parseLine(line).orElseThrow();

        assertEquals(SshKeyType.SSH_RSA, parsed.keyType());
        assertEquals("deploy@prod-server", parsed.comment());
        assertTrue(parsed.sha256Fingerprint().startsWith("SHA256:"));
        assertTrue(parsed.md5Fingerprint().matches("^[0-9a-f]{2}(:[0-9a-f]{2}){15}$"));

        PublicKey pub = parsed.toPublicKey();
        assertInstanceOf(RSAPublicKey.class, pub);
        assertArrayEquals(kp.getPublic().getEncoded(), pub.getEncoded());

        // Verify signature using converted PublicKey
        byte[] msg = "ssh-rsa-challenge".getBytes(StandardCharsets.UTF_8);
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(kp.getPrivate());
        s.update(msg);
        byte[] sig = s.sign();

        Signature v = Signature.getInstance("SHA256withRSA");
        v.initVerify(pub);
        v.update(msg);
        assertTrue(v.verify(sig));
    }

    @Test
    void parsesAndConvertsEd25519KeyWithQuotedOptions() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
        KeyPair kp = kpg.generateKeyPair();

        String rawKeyLine = SshAuthorizedKeyParser.formatPublicKey(kp.getPublic(), "alice@workstation");
        String withOptions = "from=\"10.0.0.1,10.0.0.2\",no-port-forwarding,"
                + "command=\"/usr/bin/git-shell -c \\\"$SSH_ORIGINAL_COMMAND\\\"\" " + rawKeyLine;

        SshAuthorizedKey parsed = SshAuthorizedKeyParser.parseLine(withOptions).orElseThrow();
        assertEquals(SshKeyType.SSH_ED25519, parsed.keyType());
        assertEquals("10.0.0.1,10.0.0.2", parsed.options().get("from"));
        assertEquals("true", parsed.options().get("no-port-forwarding"));
        assertEquals("/usr/bin/git-shell -c \"$SSH_ORIGINAL_COMMAND\"", parsed.options().get("command"));
        assertEquals("alice@workstation", parsed.comment());

        PublicKey pub = parsed.toPublicKey();
        assertInstanceOf(EdECPublicKey.class, pub);
        assertArrayEquals(kp.getPublic().getEncoded(), pub.getEncoded());
    }

    @Test
    void parsesAndConvertsEcdsaNistP256Key() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();

        String line = SshAuthorizedKeyParser.formatPublicKey(kp.getPublic(), "bob@ci");
        SshAuthorizedKey parsed = SshAuthorizedKeyParser.parseLine(line).orElseThrow();

        assertEquals(SshKeyType.ECDSA_SHA2_NISTP256, parsed.keyType());
        assertEquals("bob@ci", parsed.comment());

        PublicKey pub = parsed.toPublicKey();
        assertInstanceOf(ECPublicKey.class, pub);
        assertArrayEquals(kp.getPublic().getEncoded(), pub.getEncoded());
    }

    @Test
    void parsesMultiLineAuthorizedKeysFileSkippingCommentsAndBlanks() throws Exception {
        KeyPairGenerator edGen = KeyPairGenerator.getInstance("Ed25519");
        KeyPair kp1 = edGen.generateKeyPair();
        KeyPair kp2 = edGen.generateKeyPair();

        String file = """
                # Production deployment keys
                
                %s
                  # Temporary staging key
                no-X11-forwarding %s
                
                """.formatted(
                SshAuthorizedKeyParser.formatPublicKey(kp1.getPublic(), "k1@host"),
                SshAuthorizedKeyParser.formatPublicKey(kp2.getPublic(), "k2@host"));

        List<SshAuthorizedKey> keys = SshAuthorizedKeyParser.parseFile(file);
        assertEquals(2, keys.size());
        assertEquals("k1@host", keys.get(0).comment());
        assertEquals("k2@host", keys.get(1).comment());
        assertEquals("true", keys.get(1).options().get("no-X11-forwarding"));
        assertNotEquals(keys.get(0).sha256Fingerprint(), keys.get(1).sha256Fingerprint());
    }

    @Test
    void handlesBlankCommentLinesAndRejectsMalformedEntries() {
        assertEquals(Optional.empty(), SshAuthorizedKeyParser.parseLine("   "));
        assertEquals(Optional.empty(), SshAuthorizedKeyParser.parseLine("# comment line"));

        assertThrows(IllegalArgumentException.class,
                () -> SshAuthorizedKeyParser.parseLine("ssh-dss AAAAB3NzaC1kc3M= legacy@host"));
        assertThrows(IllegalArgumentException.class,
                () -> SshAuthorizedKeyParser.parseLine("ssh-ed25519 !!!not-base64!!! bad@host"));
        assertThrows(IllegalArgumentException.class,
                () -> SshAuthorizedKeyParser.parseLine("from=\"unterminated ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAA"));
    }
}
