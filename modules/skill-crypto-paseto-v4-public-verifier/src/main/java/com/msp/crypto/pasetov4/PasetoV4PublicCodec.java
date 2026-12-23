package com.msp.crypto.pasetov4;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * Pure Java 21 PASETO {@code v4.public} Ed25519 token generator and verifier implementing
 * Pre-Authentication Encoding (PAE) with optional footer and implicit assertion.
 */
public final class PasetoV4PublicCodec {

    public static final String HEADER = "v4.public.";
    private static final int ED25519_SIG_LEN = 64;
    private static final Base64.Encoder B64U = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64U_DEC = Base64.getUrlDecoder();

    public record VerifiedToken(byte[] payload, byte[] footer) {
        public String payloadUtf8() {
            return new String(payload, StandardCharsets.UTF_8);
        }

        public String footerUtf8() {
            return new String(footer, StandardCharsets.UTF_8);
        }
    }

    private PasetoV4PublicCodec() {
    }

    public static KeyPair generateEd25519KeyPair() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ed25519 unavailable", e);
        }
    }

    public static String sign(byte[] payload, PrivateKey privateKey, byte[] footer, byte[] implicitAssertion) {
        Objects.requireNonNull(payload, "payload must not be null");
        Objects.requireNonNull(privateKey, "privateKey must not be null");
        byte[] f = footer == null ? new byte[0] : footer;
        byte[] i = implicitAssertion == null ? new byte[0] : implicitAssertion;
        byte[] m2 = pae(HEADER.getBytes(StandardCharsets.US_ASCII), payload, f, i);
        byte[] sig = ed25519Sign(m2, privateKey);

        byte[] combined = new byte[payload.length + sig.length];
        System.arraycopy(payload, 0, combined, 0, payload.length);
        System.arraycopy(sig, 0, combined, payload.length, sig.length);

        String token = HEADER + B64U.encodeToString(combined);
        if (f.length > 0) {
            token = token + "." + B64U.encodeToString(f);
        }
        return token;
    }

    public static VerifiedToken verify(String token, PublicKey publicKey, byte[] implicitAssertion) {
        Objects.requireNonNull(token, "token must not be null");
        Objects.requireNonNull(publicKey, "publicKey must not be null");
        if (!token.startsWith(HEADER)) {
            throw new IllegalArgumentException("Token must start with " + HEADER);
        }
        String rest = token.substring(HEADER.length());
        int dot = rest.indexOf('.');
        String bodyB64 = dot < 0 ? rest : rest.substring(0, dot);
        byte[] footer = dot < 0 ? new byte[0] : B64U_DEC.decode(rest.substring(dot + 1));
        byte[] combined = B64U_DEC.decode(bodyB64);
        if (combined.length < ED25519_SIG_LEN) {
            throw new IllegalArgumentException("Invalid PASETO v4.public payload length");
        }
        int msgLen = combined.length - ED25519_SIG_LEN;
        byte[] payload = Arrays.copyOfRange(combined, 0, msgLen);
        byte[] sig = Arrays.copyOfRange(combined, msgLen, combined.length);
        byte[] i = implicitAssertion == null ? new byte[0] : implicitAssertion;
        byte[] m2 = pae(HEADER.getBytes(StandardCharsets.US_ASCII), payload, footer, i);
        if (!ed25519Verify(m2, sig, publicKey)) {
            throw new SecurityException("PASETO v4.public signature verification failed");
        }
        return new VerifiedToken(payload, footer);
    }

    static byte[] pae(byte[]... pieces) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeLe64(out, pieces.length);
        for (byte[] p : pieces) {
            writeLe64(out, p.length);
            out.writeBytes(p);
        }
        return out.toByteArray();
    }

    private static void writeLe64(ByteArrayOutputStream out, long v) {
        byte[] buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).array();
        out.writeBytes(buf);
    }

    private static byte[] ed25519Sign(byte[] data, PrivateKey key) {
        try {
            Signature s = Signature.getInstance("Ed25519");
            s.initSign(key);
            s.update(data);
            return s.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ed25519 signing failed", e);
        }
    }

    private static boolean ed25519Verify(byte[] data, byte[] sig, PublicKey key) {
        try {
            Signature s = Signature.getInstance("Ed25519");
            s.initVerify(key);
            s.update(data);
            return s.verify(sig);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }
}
