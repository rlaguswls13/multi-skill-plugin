package com.msp.sys.bomconv;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * Detects and strips UTF-8 / UTF-16BE / UTF-16LE BOM headers and converts encoded bytes between charsets.
 */
public final class FileEncodingBomConverter {

    public enum BomType {
        NONE(0, StandardCharsets.UTF_8),
        UTF_8(3, StandardCharsets.UTF_8),
        UTF_16_BE(2, StandardCharsets.UTF_16BE),
        UTF_16_LE(2, StandardCharsets.UTF_16LE);

        private final int length;
        private final Charset charset;

        BomType(int length, Charset charset) {
            this.length = length;
            this.charset = charset;
        }

        public int length() { return length; }
        public Charset charset() { return charset; }
    }

    private FileEncodingBomConverter() {
    }

    public static BomType detectBom(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xEF
                && (data[1] & 0xFF) == 0xBB
                && (data[2] & 0xFF) == 0xBF) {
            return BomType.UTF_8;
        }
        if (data.length >= 2 && (data[0] & 0xFF) == 0xFE && (data[1] & 0xFF) == 0xFF) {
            return BomType.UTF_16_BE;
        }
        if (data.length >= 2 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xFE) {
            return BomType.UTF_16_LE;
        }
        return BomType.NONE;
    }

    public static byte[] stripBom(byte[] data) {
        BomType bom = detectBom(data);
        if (bom == BomType.NONE) return data.clone();
        return Arrays.copyOfRange(data, bom.length(), data.length);
    }

    public static byte[] convert(byte[] data, Charset fallbackSourceCharset, Charset targetCharset, boolean includeUtf8Bom) {
        Objects.requireNonNull(data, "data must not be null");
        Objects.requireNonNull(targetCharset, "targetCharset must not be null");
        BomType bom = detectBom(data);
        Charset source = bom != BomType.NONE ? bom.charset()
                : Objects.requireNonNull(fallbackSourceCharset, "fallbackSourceCharset must not be null");
        String text = new String(data, bom.length(), data.length - bom.length(), source);
        byte[] encoded = text.getBytes(targetCharset);
        if (includeUtf8Bom && StandardCharsets.UTF_8.equals(targetCharset)) {
            byte[] withBom = new byte[3 + encoded.length];
            withBom[0] = (byte) 0xEF;
            withBom[1] = (byte) 0xBB;
            withBom[2] = (byte) 0xBF;
            System.arraycopy(encoded, 0, withBom, 3, encoded.length);
            return withBom;
        }
        return encoded;
    }
}
