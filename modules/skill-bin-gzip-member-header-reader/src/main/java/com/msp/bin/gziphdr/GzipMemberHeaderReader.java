package com.msp.bin.gziphdr;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java RFC 1952 GZIP member header and trailer metadata reader.
 */
public final class GzipMemberHeaderReader {

    public record GzipMeta(
            int compressionMethod,
            int flags,
            long mtimeEpochSeconds,
            int osCode,
            String originalFilename,
            String comment,
            long crc32,
            long isize) {}

    private GzipMemberHeaderReader() {
    }

    public static GzipMeta read(byte[] gzipBytes) {
        Objects.requireNonNull(gzipBytes, "gzipBytes must not be null");
        if (gzipBytes.length < 18) {
            throw new IllegalArgumentException("Input too small for a valid GZIP member");
        }
        if ((gzipBytes[0] & 0xFF) != 0x1F || (gzipBytes[1] & 0xFF) != 0x8B) {
            throw new IllegalArgumentException("Invalid GZIP magic bytes");
        }
        int cm = gzipBytes[2] & 0xFF;
        int flg = gzipBytes[3] & 0xFF;
        ByteBuffer le = ByteBuffer.wrap(gzipBytes).order(ByteOrder.LITTLE_ENDIAN);
        long mtime = Integer.toUnsignedLong(le.getInt(4));
        int os = gzipBytes[9] & 0xFF;

        int pos = 10;
        if ((flg & 0x04) != 0) { // FEXTRA
            int xlen = Short.toUnsignedInt(le.getShort(pos));
            pos += 2 + xlen;
        }
        String fname = null;
        if ((flg & 0x08) != 0) { // FNAME
            int end = indexOfZero(gzipBytes, pos);
            fname = new String(gzipBytes, pos, end - pos, StandardCharsets.ISO_8859_1);
            pos = end + 1;
        }
        String fcomment = null;
        if ((flg & 0x10) != 0) { // FCOMMENT
            int end = indexOfZero(gzipBytes, pos);
            fcomment = new String(gzipBytes, pos, end - pos, StandardCharsets.ISO_8859_1);
            pos = end + 1;
        }
        if ((flg & 0x02) != 0) { // FHCRC
            pos += 2;
        }
        if (pos > gzipBytes.length - 8) {
            throw new IllegalArgumentException("Truncated GZIP header");
        }
        long crc32 = Integer.toUnsignedLong(le.getInt(gzipBytes.length - 8));
        long isize = Integer.toUnsignedLong(le.getInt(gzipBytes.length - 4));
        return new GzipMeta(cm, flg, mtime, os, fname, fcomment, crc32, isize);
    }

    private static int indexOfZero(byte[] data, int from) {
        for (int i = from; i < data.length; i++) {
            if (data[i] == 0) return i;
        }
        throw new IllegalArgumentException("Unterminated NUL-delimited GZIP header field");
    }
}
