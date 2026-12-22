package com.msp.bin.pngmeta;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.CRC32;

/**
 * PNG binary chunk parser ({@code IHDR}, {@code tEXt}, {@code iTXt}, {@code eXIf}, {@code IDAT}, {@code IEND})
 * with CRC-32 verification, text metadata extraction, and ancillary metadata stripping.
 */
public final class PngChunkMetadataReader {

    public static final byte[] PNG_SIGNATURE = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};

    public record PngChunk(String type, byte[] data, int crc, boolean crcValid) {
        public boolean isCritical() {
            return Character.isUpperCase(type.charAt(0));
        }
    }

    public record IhdrInfo(int width, int height, int bitDepth, int colorType) {}

    private PngChunkMetadataReader() {}

    public static List<PngChunk> parseChunks(byte[] pngBytes) {
        Objects.requireNonNull(pngBytes, "pngBytes cannot be null");
        if (pngBytes.length < 8 || !Arrays.equals(Arrays.copyOf(pngBytes, 8), PNG_SIGNATURE)) {
            throw new IllegalArgumentException("Invalid PNG signature");
        }
        List<PngChunk> chunks = new ArrayList<>();
        ByteBuffer buf = ByteBuffer.wrap(pngBytes);
        buf.position(8);
        while (buf.remaining() >= 12) {
            int len = buf.getInt();
            if (len < 0 || buf.remaining() < 4 + len + 4) {
                throw new IllegalArgumentException("Truncated PNG chunk");
            }
            byte[] typeBytes = new byte[4];
            buf.get(typeBytes);
            String type = new String(typeBytes, StandardCharsets.US_ASCII);
            byte[] data = new byte[len];
            buf.get(data);
            int crc = buf.getInt();

            CRC32 calc = new CRC32();
            calc.update(typeBytes);
            calc.update(data);
            boolean valid = ((int) calc.getValue()) == crc;
            chunks.add(new PngChunk(type, data, crc, valid));
            if ("IEND".equals(type)) {
                break;
            }
        }
        return List.copyOf(chunks);
    }

    public static IhdrInfo readIhdr(byte[] pngBytes) {
        for (PngChunk c : parseChunks(pngBytes)) {
            if ("IHDR".equals(c.type()) && c.data().length >= 13) {
                ByteBuffer b = ByteBuffer.wrap(c.data());
                return new IhdrInfo(b.getInt(), b.getInt(), b.get() & 0xFF, b.get() & 0xFF);
            }
        }
        throw new IllegalArgumentException("Missing IHDR chunk");
    }

    public static Map<String, String> extractTextMetadata(byte[] pngBytes) {
        Map<String, String> meta = new LinkedHashMap<>();
        for (PngChunk c : parseChunks(pngBytes)) {
            if ("tEXt".equals(c.type())) {
                int nul = indexOfZero(c.data());
                if (nul > 0) {
                    String key = new String(c.data(), 0, nul, StandardCharsets.ISO_8859_1);
                    String val = new String(c.data(), nul + 1, c.data().length - nul - 1, StandardCharsets.ISO_8859_1);
                    meta.put(key, val);
                }
            }
        }
        return Collections.unmodifiableMap(meta);
    }

    public static byte[] stripAncillaryChunks(byte[] pngBytes) {
        List<PngChunk> chunks = parseChunks(pngBytes);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(PNG_SIGNATURE);
        for (PngChunk c : chunks) {
            if (c.isCritical()) {
                writeChunk(out, c.type(), c.data());
            }
        }
        return out.toByteArray();
    }

    public static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        out.writeBytes(ByteBuffer.allocate(4).putInt(data.length).array());
        out.writeBytes(typeBytes);
        out.writeBytes(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static int indexOfZero(byte[] arr) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == 0) return i;
        }
        return -1;
    }
}
