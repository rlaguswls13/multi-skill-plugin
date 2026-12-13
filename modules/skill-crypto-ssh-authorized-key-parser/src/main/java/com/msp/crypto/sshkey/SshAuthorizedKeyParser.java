package com.msp.crypto.sshkey;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.EdECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 OpenSSH {@code authorized_keys} parser, fingerprint calculator, and JCA {@link PublicKey} converter.
 * Supports {@code ssh-rsa}, {@code ssh-ed25519}, and {@code ecdsa-sha2-nistp256}.
 */
public final class SshAuthorizedKeyParser {

    // X.509 SPKI DER header for Ed25519 (OID 1.3.101.112) followed by 32-byte raw key
    private static final byte[] ED25519_SPKI_PREFIX = new byte[]{
            0x30, 0x2a,
            0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70,
            0x03, 0x21, 0x00
    };

    // X.509 SPKI DER header for EC P-256 (secp256r1) followed by 65-byte uncompressed point (0x04 || X || Y)
    private static final byte[] P256_SPKI_PREFIX = new byte[]{
            0x30, 0x59,
            0x30, 0x13,
            0x06, 0x07, 0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x02, 0x01,
            0x06, 0x08, 0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x03, 0x01, 0x07,
            0x03, 0x42, 0x00
    };

    private SshAuthorizedKeyParser() {
    }

    /**
     * Parses a multi-line OpenSSH {@code authorized_keys} file, ignoring blank lines and {@code #} comments.
     */
    public static List<SshAuthorizedKey> parseFile(String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }
        List<SshAuthorizedKey> keys = new ArrayList<>();
        String[] lines = content.split("\\R");
        for (String line : lines) {
            parseLine(line).ifPresent(keys::add);
        }
        return List.copyOf(keys);
    }

    /**
     * Parses a single {@code authorized_keys} line. Returns {@link Optional#empty()} for blank or {@code #} comment lines.
     */
    public static Optional<SshAuthorizedKey> parseLine(String line) {
        if (line == null) {
            return Optional.empty();
        }
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return Optional.empty();
        }

        int pos = 0;
        String rawOptions = "";
        Map<String, String> options = Map.of();

        Token first = readToken(trimmed, pos);
        Optional<SshKeyType> maybeType = SshKeyType.fromWireName(first.text());
        SshKeyType keyType;
        if (maybeType.isPresent()) {
            keyType = maybeType.get();
            pos = first.nextIndex();
        } else {
            // First token is options (which may include quoted values containing whitespace)
            Token optToken = readOptionsToken(trimmed, pos);
            rawOptions = optToken.text();
            options = parseOptions(rawOptions);
            pos = optToken.nextIndex();

            Token typeToken = readToken(trimmed, pos);
            keyType = SshKeyType.fromWireName(typeToken.text())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Unsupported or missing SSH key type: '" + typeToken.text() + "'"));
            pos = typeToken.nextIndex();
        }

        Token base64Token = readToken(trimmed, pos);
        if (base64Token.text().isEmpty()) {
            throw new IllegalArgumentException("Missing base64 key blob for " + keyType.wireName());
        }
        byte[] blob;
        try {
            blob = Base64.getDecoder().decode(base64Token.text());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid base64 key blob", e);
        }

        // Validate inner SSH wire algorithm identifier matches outer keyType
        WireReader reader = new WireReader(blob);
        String wireAlg = reader.readString();
        if (!keyType.wireName().equals(wireAlg)) {
            throw new IllegalArgumentException(
                    "Key blob wire algorithm '" + wireAlg + "' does not match declared type '" + keyType.wireName() + "'");
        }

        String comment = base64Token.nextIndex() < trimmed.length()
                ? trimmed.substring(base64Token.nextIndex()).trim()
                : "";

        String sha256Fp = computeSha256Fingerprint(blob);
        String md5Fp = computeMd5Fingerprint(blob);

        return Optional.of(new SshAuthorizedKey(
                keyType, options, rawOptions, base64Token.text(), blob, comment, sha256Fp, md5Fp));
    }

    /**
     * Converts a parsed {@link SshAuthorizedKey} into a Java {@link PublicKey}.
     */
    public static PublicKey toPublicKey(SshAuthorizedKey key) throws GeneralSecurityException {
        Objects.requireNonNull(key, "key must not be null");
        WireReader reader = new WireReader(key.keyBlob());
        String wireAlg = reader.readString();
        if (!key.keyType().wireName().equals(wireAlg)) {
            throw new IllegalArgumentException("Mismatched SSH wire algorithm: " + wireAlg);
        }

        return switch (key.keyType()) {
            case SSH_RSA -> {
                BigInteger e = reader.readMpInt();
                BigInteger n = reader.readMpInt();
                if (reader.hasRemaining()) {
                    throw new IllegalArgumentException("Trailing bytes in ssh-rsa key blob");
                }
                yield KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(n, e));
            }
            case SSH_ED25519 -> {
                byte[] rawKey = reader.readBytes();
                if (rawKey.length != 32 || reader.hasRemaining()) {
                    throw new IllegalArgumentException("Invalid ssh-ed25519 public key length: " + rawKey.length);
                }
                byte[] spki = new byte[ED25519_SPKI_PREFIX.length + 32];
                System.arraycopy(ED25519_SPKI_PREFIX, 0, spki, 0, ED25519_SPKI_PREFIX.length);
                System.arraycopy(rawKey, 0, spki, ED25519_SPKI_PREFIX.length, 32);
                yield KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(spki));
            }
            case ECDSA_SHA2_NISTP256 -> {
                String curve = reader.readString();
                if (!"nistp256".equals(curve)) {
                    throw new IllegalArgumentException("Expected curve nistp256, got: " + curve);
                }
                byte[] point = reader.readBytes();
                if (point.length != 65 || point[0] != 0x04 || reader.hasRemaining()) {
                    throw new IllegalArgumentException("Invalid uncompressed P-256 EC point");
                }
                byte[] spki = new byte[P256_SPKI_PREFIX.length + 65];
                System.arraycopy(P256_SPKI_PREFIX, 0, spki, 0, P256_SPKI_PREFIX.length);
                System.arraycopy(point, 0, spki, P256_SPKI_PREFIX.length, 65);
                yield KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(spki));
            }
        };
    }

    /**
     * Formats a Java {@link RSAPublicKey}, {@link EdECPublicKey} (Ed25519), or {@link ECPublicKey} (P-256)
     * into an OpenSSH {@code authorized_keys} line.
     */
    public static String formatPublicKey(PublicKey publicKey, String comment) {
        Objects.requireNonNull(publicKey, "publicKey must not be null");
        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        String keyType;

        if (publicKey instanceof RSAPublicKey rsa) {
            keyType = SshKeyType.SSH_RSA.wireName();
            writeString(wire, keyType);
            writeBytes(wire, rsa.getPublicExponent().toByteArray());
            writeBytes(wire, rsa.getModulus().toByteArray());
        } else if (publicKey instanceof EdECPublicKey) {
            byte[] spki = publicKey.getEncoded();
            if (spki.length != ED25519_SPKI_PREFIX.length + 32
                    || !Arrays.equals(spki, 0, ED25519_SPKI_PREFIX.length, ED25519_SPKI_PREFIX, 0, ED25519_SPKI_PREFIX.length)) {
                throw new IllegalArgumentException("Only Ed25519 EdECPublicKey is supported");
            }
            keyType = SshKeyType.SSH_ED25519.wireName();
            writeString(wire, keyType);
            writeBytes(wire, Arrays.copyOfRange(spki, ED25519_SPKI_PREFIX.length, spki.length));
        } else if (publicKey instanceof ECPublicKey) {
            byte[] spki = publicKey.getEncoded();
            if (spki.length != P256_SPKI_PREFIX.length + 65
                    || !Arrays.equals(spki, 0, P256_SPKI_PREFIX.length, P256_SPKI_PREFIX, 0, P256_SPKI_PREFIX.length)) {
                throw new IllegalArgumentException("Only NIST P-256 (secp256r1) ECPublicKey is supported");
            }
            keyType = SshKeyType.ECDSA_SHA2_NISTP256.wireName();
            writeString(wire, keyType);
            writeString(wire, "nistp256");
            writeBytes(wire, Arrays.copyOfRange(spki, P256_SPKI_PREFIX.length, spki.length));
        } else {
            throw new IllegalArgumentException("Unsupported PublicKey type: " + publicKey.getAlgorithm());
        }

        String b64 = Base64.getEncoder().encodeToString(wire.toByteArray());
        if (comment != null && !comment.isBlank()) {
            return keyType + " " + b64 + " " + comment.trim();
        }
        return keyType + " " + b64;
    }

    public static String computeSha256Fingerprint(byte[] keyBlob) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(keyBlob);
            return "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public static String computeMd5Fingerprint(byte[] keyBlob) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(keyBlob);
            StringBuilder sb = new StringBuilder(digest.length * 3 - 1);
            for (int i = 0; i < digest.length; i++) {
                if (i > 0) sb.append(':');
                sb.append(String.format("%02x", digest[i] & 0xFF));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 not available", e);
        }
    }

    // -------------------------------------------------------------------------
    // Tokenization & Options Parsing
    // -------------------------------------------------------------------------

    private record Token(String text, int nextIndex) {
    }

    private static Token readToken(String s, int start) {
        int i = skipWhitespace(s, start);
        int begin = i;
        while (i < s.length() && !Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return new Token(s.substring(begin, i), i);
    }

    private static Token readOptionsToken(String s, int start) {
        int i = skipWhitespace(s, start);
        int begin = i;
        boolean inQuotes = false;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && inQuotes && i + 1 < s.length()) {
                i += 2;
                continue;
            }
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (!inQuotes && Character.isWhitespace(c)) {
                break;
            }
            i++;
        }
        if (inQuotes) {
            throw new IllegalArgumentException("Unterminated quote in authorized_keys options");
        }
        return new Token(s.substring(begin, i), i);
    }

    private static Map<String, String> parseOptions(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        int i = 0;
        while (i < raw.length()) {
            int keyStart = i;
            while (i < raw.length() && raw.charAt(i) != ',' && raw.charAt(i) != '=') {
                i++;
            }
            String key = raw.substring(keyStart, i).trim();
            if (key.isEmpty()) {
                throw new IllegalArgumentException("Empty option key in authorized_keys options: " + raw);
            }
            if (i < raw.length() && raw.charAt(i) == '=') {
                i++; // skip '='
                StringBuilder val = new StringBuilder();
                if (i < raw.length() && raw.charAt(i) == '"') {
                    i++; // skip opening quote
                    while (i < raw.length()) {
                        char c = raw.charAt(i++);
                        if (c == '\\' && i < raw.length()) {
                            val.append(raw.charAt(i++));
                        } else if (c == '"') {
                            break;
                        } else {
                            val.append(c);
                        }
                    }
                } else {
                    while (i < raw.length() && raw.charAt(i) != ',') {
                        val.append(raw.charAt(i++));
                    }
                }
                map.put(key, val.toString());
            } else {
                map.put(key, "true");
            }
            if (i < raw.length() && raw.charAt(i) == ',') {
                i++;
            }
        }
        return map;
    }

    private static int skipWhitespace(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static void writeString(ByteArrayOutputStream out, String value) {
        writeBytes(out, value.getBytes(StandardCharsets.US_ASCII));
    }

    private static void writeBytes(ByteArrayOutputStream out, byte[] data) {
        out.write((data.length >>> 24) & 0xFF);
        out.write((data.length >>> 16) & 0xFF);
        out.write((data.length >>> 8) & 0xFF);
        out.write(data.length & 0xFF);
        out.writeBytes(data);
    }

    private static final class WireReader {
        private final ByteBuffer buf;

        WireReader(byte[] data) {
            this.buf = ByteBuffer.wrap(data);
        }

        byte[] readBytes() {
            if (buf.remaining() < 4) {
                throw new IllegalArgumentException("Truncated SSH wire length");
            }
            int len = buf.getInt();
            if (len < 0 || len > buf.remaining()) {
                throw new IllegalArgumentException("Invalid SSH wire field length: " + len);
            }
            byte[] out = new byte[len];
            buf.get(out);
            return out;
        }

        String readString() {
            return new String(readBytes(), StandardCharsets.US_ASCII);
        }

        BigInteger readMpInt() {
            byte[] bytes = readBytes();
            if (bytes.length == 0) {
                return BigInteger.ZERO;
            }
            return new BigInteger(bytes);
        }

        boolean hasRemaining() {
            return buf.hasRemaining();
        }
    }
}
