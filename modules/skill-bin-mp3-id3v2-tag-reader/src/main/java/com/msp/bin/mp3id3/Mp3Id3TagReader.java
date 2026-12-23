package com.msp.bin.mp3id3;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Lightweight MP3 ID3v1 and ID3v2.3 metadata tag reader & builder.
 */
public final class Mp3Id3TagReader {

    public record Id3Metadata(String version, String title, String artist, String album, String year, Map<String, String> frames) {
    }

    private Mp3Id3TagReader() {
    }

    public static Id3Metadata read(byte[] mp3Bytes) {
        Objects.requireNonNull(mp3Bytes, "mp3Bytes must not be null");
        if (mp3Bytes.length >= 10 && mp3Bytes[0] == 'I' && mp3Bytes[1] == 'D' && mp3Bytes[2] == '3') {
            return parseId3v2(mp3Bytes);
        }
        if (mp3Bytes.length >= 128) {
            int off = mp3Bytes.length - 128;
            if (mp3Bytes[off] == 'T' && mp3Bytes[off + 1] == 'A' && mp3Bytes[off + 2] == 'G') {
                String title = readFixed(mp3Bytes, off + 3, 30);
                String artist = readFixed(mp3Bytes, off + 33, 30);
                String album = readFixed(mp3Bytes, off + 63, 30);
                String year = readFixed(mp3Bytes, off + 93, 4);
                return new Id3Metadata("ID3v1", title, artist, album, year, Map.of());
            }
        }
        throw new IllegalArgumentException("No ID3v1 or ID3v2 tag found");
    }

    public static byte[] buildId3v23(Map<String, String> textFrames) {
        ByteArrayOutputStream framesBuf = new ByteArrayOutputStream();
        for (var e : textFrames.entrySet()) {
            byte[] id = e.getKey().getBytes(StandardCharsets.US_ASCII);
            if (id.length != 4) throw new IllegalArgumentException("Frame ID must be 4 ASCII chars: " + e.getKey());
            byte[] val = e.getValue().getBytes(StandardCharsets.UTF_8);
            int frameSize = 1 + val.length;
            framesBuf.writeBytes(id);
            framesBuf.write((frameSize >> 24) & 0xFF);
            framesBuf.write((frameSize >> 16) & 0xFF);
            framesBuf.write((frameSize >> 8) & 0xFF);
            framesBuf.write(frameSize & 0xFF);
            framesBuf.write(0); // flags
            framesBuf.write(0);
            framesBuf.write(3); // UTF-8 encoding byte
            framesBuf.writeBytes(val);
        }
        byte[] body = framesBuf.toByteArray();
        int sz = body.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream(10 + sz);
        out.writeBytes(new byte[]{'I', 'D', '3', 3, 0, 0});
        out.write((sz >> 21) & 0x7F);
        out.write((sz >> 14) & 0x7F);
        out.write((sz >> 7) & 0x7F);
        out.write(sz & 0x7F);
        out.writeBytes(body);
        return out.toByteArray();
    }

    private static Id3Metadata parseId3v2(byte[] data) {
        int major = data[3] & 0xFF;
        int minor = data[4] & 0xFF;
        int tagSize = ((data[6] & 0x7F) << 21) | ((data[7] & 0x7F) << 14) | ((data[8] & 0x7F) << 7) | (data[9] & 0x7F);
        int end = Math.min(data.length, 10 + tagSize);
        int pos = 10;
        Map<String, String> frames = new LinkedHashMap<>();
        while (pos + 10 <= end) {
            if (data[pos] == 0) break;
            String id = new String(data, pos, 4, StandardCharsets.US_ASCII);
            int size = ((data[pos + 4] & 0xFF) << 24) | ((data[pos + 5] & 0xFF) << 16)
                    | ((data[pos + 6] & 0xFF) << 8) | (data[pos + 7] & 0xFF);
            pos += 10;
            if (size <= 0 || pos + size > end) break;
            int enc = data[pos] & 0xFF;
            String text = switch (enc) {
                case 3 -> new String(data, pos + 1, size - 1, StandardCharsets.UTF_8);
                default -> new String(data, pos + 1, size - 1, StandardCharsets.ISO_8859_1);
            };
            frames.put(id, text.replace("\0", "").trim());
            pos += size;
        }
        return new Id3Metadata("ID3v2." + major + "." + minor,
                frames.getOrDefault("TIT2", ""),
                frames.getOrDefault("TPE1", ""),
                frames.getOrDefault("TALB", ""),
                frames.getOrDefault("TYER", ""),
                Collections.unmodifiableMap(frames));
    }

    private static String readFixed(byte[] data, int off, int len) {
        return new String(data, off, len, StandardCharsets.ISO_8859_1).replace("\0", "").trim();
    }
}
