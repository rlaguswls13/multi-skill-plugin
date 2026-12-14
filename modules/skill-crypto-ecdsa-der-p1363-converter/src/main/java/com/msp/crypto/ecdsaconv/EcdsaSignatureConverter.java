package com.msp.crypto.ecdsaconv;

import java.util.Arrays;
import java.util.Objects;

/**
 * Bidirectional ECDSA signature converter between ASN.1 DER and IEEE P1363 (r || s) formats
 * supporting P-256 (32B), P-384 (48B), and P-521 (66B) (Pure Java 21).
 */
public final class EcdsaSignatureConverter {

    public enum Curve {
        P256(32),
        P384(48),
        P521(66);

        private final int coordinateBytes;

        Curve(int coordinateBytes) {
            this.coordinateBytes = coordinateBytes;
        }

        public int coordinateBytes() {
            return coordinateBytes;
        }

        public int p1363Length() {
            return coordinateBytes * 2;
        }
    }

    private EcdsaSignatureConverter() {
    }

    public static byte[] derToP1363(byte[] der, Curve curve) {
        return derToP1363(der, Objects.requireNonNull(curve, "curve").coordinateBytes());
    }

    public static byte[] derToP1363(byte[] der, int coordinateBytes) {
        Objects.requireNonNull(der, "der");
        if (coordinateBytes <= 0) throw new IllegalArgumentException("coordinateBytes must be > 0");
        if (der.length < 8 || der[0] != 0x30) {
            throw new IllegalArgumentException("Invalid DER ECDSA signature: missing SEQUENCE tag");
        }
        int offset = 1;
        int seqLen;
        int lenByte = der[offset++] & 0xFF;
        if ((lenByte & 0x80) == 0) {
            seqLen = lenByte;
        } else {
            int numBytes = lenByte & 0x7F;
            if (numBytes == 0 || numBytes > 2 || offset + numBytes > der.length) {
                throw new IllegalArgumentException("Invalid DER SEQUENCE length");
            }
            seqLen = 0;
            for (int i = 0; i < numBytes; i++) {
                seqLen = (seqLen << 8) | (der[offset++] & 0xFF);
            }
        }
        if (offset + seqLen != der.length) {
            throw new IllegalArgumentException("DER SEQUENCE length mismatch");
        }

        byte[] r = readInteger(der, offset);
        offset += 2 + (der[offset + 1] & 0xFF);
        byte[] s = readInteger(der, offset);
        offset += 2 + (der[offset + 1] & 0xFF);
        if (offset != der.length) {
            throw new IllegalArgumentException("Trailing bytes after DER integers");
        }

        byte[] out = new byte[coordinateBytes * 2];
        copyFixedWidth(r, out, 0, coordinateBytes);
        copyFixedWidth(s, out, coordinateBytes, coordinateBytes);
        return out;
    }

    public static byte[] p1363ToDer(byte[] p1363) {
        Objects.requireNonNull(p1363, "p1363");
        if (p1363.length == 0 || (p1363.length & 1) != 0) {
            throw new IllegalArgumentException("P1363 signature length must be a positive even number");
        }
        int half = p1363.length / 2;
        byte[] rDer = encodeDerInteger(p1363, 0, half);
        byte[] sDer = encodeDerInteger(p1363, half, half);
        int contentLen = rDer.length + sDer.length;

        int headerLen = contentLen < 128 ? 2 : 3;
        byte[] out = new byte[headerLen + contentLen];
        int pos = 0;
        out[pos++] = 0x30;
        if (contentLen < 128) {
            out[pos++] = (byte) contentLen;
        } else {
            out[pos++] = (byte) 0x81;
            out[pos++] = (byte) contentLen;
        }
        System.arraycopy(rDer, 0, out, pos, rDer.length);
        pos += rDer.length;
        System.arraycopy(sDer, 0, out, pos, sDer.length);
        return out;
    }

    private static byte[] readInteger(byte[] der, int offset) {
        if (offset + 2 > der.length || der[offset] != 0x02) {
            throw new IllegalArgumentException("Expected DER INTEGER tag at offset " + offset);
        }
        int len = der[offset + 1] & 0xFF;
        if (len == 0 || offset + 2 + len > der.length) {
            throw new IllegalArgumentException("Invalid DER INTEGER length");
        }
        return Arrays.copyOfRange(der, offset + 2, offset + 2 + len);
    }

    private static void copyFixedWidth(byte[] integerBytes, byte[] dest, int destOffset, int width) {
        int start = 0;
        while (start < integerBytes.length - 1 && integerBytes[start] == 0) {
            start++;
        }
        int sigLen = integerBytes.length - start;
        if (sigLen > width) {
            throw new IllegalArgumentException("Integer length " + sigLen + " exceeds curve width " + width);
        }
        System.arraycopy(integerBytes, start, dest, destOffset + (width - sigLen), sigLen);
    }

    private static byte[] encodeDerInteger(byte[] src, int offset, int len) {
        int start = offset;
        int end = offset + len;
        while (start < end - 1 && src[start] == 0) {
            start++;
        }
        int sigLen = end - start;
        boolean needsLeadingZero = (src[start] & 0x80) != 0;
        int intLen = sigLen + (needsLeadingZero ? 1 : 0);
        byte[] out = new byte[2 + intLen];
        out[0] = 0x02;
        out[1] = (byte) intLen;
        int pos = 2;
        if (needsLeadingZero) {
            out[pos++] = 0x00;
        }
        System.arraycopy(src, start, out, pos, sigLen);
        return out;
    }
}
