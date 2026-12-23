package com.msp.sys.digeststream;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Pure Java 21 single-pass streaming byte-counter and cryptographic digest wrapper (SHA-256 / SHA-512).
 */
public final class CountingDigestStream {

    public record DigestSummary(long byteCount, String algorithm, String hexDigest) {}

    private CountingDigestStream() {}

    public static DigestSummary copyAndDigest(InputStream in, OutputStream out, String algorithm) throws IOException {
        MessageDigest md = newDigest(algorithm);
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            md.update(buf, 0, n);
            if (out != null) out.write(buf, 0, n);
            total += n;
        }
        return new DigestSummary(total, algorithm, HexFormat.of().formatHex(md.digest()));
    }

    public static DigestSummary digestOnly(InputStream in, String algorithm) throws IOException {
        return copyAndDigest(in, null, algorithm);
    }

    public static final class CountingDigestOutputStream extends FilterOutputStream {
        private final MessageDigest md;
        private final String algorithm;
        private long count;

        public CountingDigestOutputStream(OutputStream out, String algorithm) {
            super(out);
            this.algorithm = algorithm;
            this.md = newDigest(algorithm);
        }

        @Override
        public void write(int b) throws IOException {
            out.write(b);
            md.update((byte) b);
            count++;
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len);
            md.update(b, off, len);
            count += len;
        }

        public DigestSummary finish() {
            return new DigestSummary(count, algorithm, HexFormat.of().formatHex(md.digest()));
        }
    }

    private static MessageDigest newDigest(String algorithm) {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalArgumentException("Unsupported digest algorithm: " + algorithm, e);
        }
    }
}
