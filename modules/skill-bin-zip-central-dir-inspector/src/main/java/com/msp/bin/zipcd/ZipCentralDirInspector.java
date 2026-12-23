package com.msp.bin.zipcd;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Inspects ZIP archive entries directly from the End-of-Central-Directory (EOCD) and
 * Central Directory records without decompressing any entry payload.
 */
public final class ZipCentralDirInspector {

    private static final int EOCD_SIG = 0x06054b50;
    private static final int CD_SIG = 0x02014b50;

    public record ZipEntryMeta(
            String name,
            int compressionMethod,
            long compressedSize,
            long uncompressedSize,
            long crc32) {
        public double expansionRatio() {
            return compressedSize == 0 ? 1.0 : (double) uncompressedSize / compressedSize;
        }
    }

    private ZipCentralDirInspector() {
    }

    public static List<ZipEntryMeta> inspect(byte[] zipBytes) {
        Objects.requireNonNull(zipBytes, "zipBytes must not be null");
        if (zipBytes.length < 22) {
            throw new IllegalArgumentException("Input too small to be a ZIP archive");
        }
        ByteBuffer buf = ByteBuffer.wrap(zipBytes).order(ByteOrder.LITTLE_ENDIAN);
        int eocdPos = findEocd(buf, zipBytes.length);
        if (eocdPos < 0) {
            throw new IllegalArgumentException("ZIP End-of-Central-Directory signature not found");
        }
        int totalEntries = Short.toUnsignedInt(buf.getShort(eocdPos + 10));
        int cdOffset = buf.getInt(eocdPos + 16);
        if (cdOffset < 0 || cdOffset > zipBytes.length) {
            throw new IllegalArgumentException("Invalid Central Directory offset: " + cdOffset);
        }

        List<ZipEntryMeta> entries = new ArrayList<>(totalEntries);
        int pos = cdOffset;
        for (int i = 0; i < totalEntries && pos + 46 <= zipBytes.length; i++) {
            if (buf.getInt(pos) != CD_SIG) {
                throw new IllegalArgumentException("Invalid Central Directory header at offset " + pos);
            }
            int method = Short.toUnsignedInt(buf.getShort(pos + 10));
            long crc = Integer.toUnsignedLong(buf.getInt(pos + 16));
            long compSize = Integer.toUnsignedLong(buf.getInt(pos + 20));
            long uncompSize = Integer.toUnsignedLong(buf.getInt(pos + 24));
            int nameLen = Short.toUnsignedInt(buf.getShort(pos + 28));
            int extraLen = Short.toUnsignedInt(buf.getShort(pos + 30));
            int commentLen = Short.toUnsignedInt(buf.getShort(pos + 32));
            String name = new String(zipBytes, pos + 46, nameLen, StandardCharsets.UTF_8);
            entries.add(new ZipEntryMeta(name, method, compSize, uncompSize, crc));
            pos += 46 + nameLen + extraLen + commentLen;
        }
        return List.copyOf(entries);
    }

    private static int findEocd(ByteBuffer buf, int len) {
        int minPos = Math.max(0, len - 65557);
        for (int i = len - 22; i >= minPos; i--) {
            if (buf.getInt(i) == EOCD_SIG) {
                return i;
            }
        }
        return -1;
    }
}
