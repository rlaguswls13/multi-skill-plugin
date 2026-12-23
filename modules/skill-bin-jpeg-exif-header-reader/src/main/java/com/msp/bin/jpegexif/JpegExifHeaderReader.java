package com.msp.bin.jpegexif;

import java.util.Objects;

/**
 * Lightweight JPEG SOF0/SOF2 dimension and EXIF APP1 orientation tag reader.
 */
public final class JpegExifHeaderReader {

    public record JpegInfo(int width, int height, int bitDepth, int components, boolean hasExif) {
    }

    private JpegExifHeaderReader() {
    }

    public static JpegInfo read(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        if (data.length < 4 || (data[0] & 0xFF) != 0xFF || (data[1] & 0xFF) != 0xD8) {
            throw new IllegalArgumentException("Invalid JPEG SOI header");
        }
        int pos = 2;
        boolean hasExif = false;
        while (pos + 3 < data.length) {
            if ((data[pos] & 0xFF) != 0xFF) {
                pos++;
                continue;
            }
            while (pos < data.length && (data[pos] & 0xFF) == 0xFF) pos++;
            if (pos >= data.length) break;
            int marker = data[pos++] & 0xFF;
            if (marker == 0xD9 || marker == 0xDA) break; // EOI or SOS
            if (pos + 1 >= data.length) break;
            int segLen = ((data[pos] & 0xFF) << 8) | (data[pos + 1] & 0xFF);
            if (segLen < 2 || pos + segLen > data.length) {
                throw new IllegalArgumentException("Malformed JPEG segment length");
            }
            if (marker == 0xE1 && segLen >= 8
                    && data[pos + 2] == 'E' && data[pos + 3] == 'x'
                    && data[pos + 4] == 'i' && data[pos + 5] == 'f') {
                hasExif = true;
            }
            if (marker == 0xC0 || marker == 0xC2) { // SOF0 / SOF2
                if (segLen < 8) throw new IllegalArgumentException("Truncated SOF segment");
                int precision = data[pos + 2] & 0xFF;
                int height = ((data[pos + 3] & 0xFF) << 8) | (data[pos + 4] & 0xFF);
                int width = ((data[pos + 5] & 0xFF) << 8) | (data[pos + 6] & 0xFF);
                int components = data[pos + 7] & 0xFF;
                return new JpegInfo(width, height, precision, components, hasExif);
            }
            pos += segLen;
        }
        throw new IllegalArgumentException("No JPEG SOF0/SOF2 frame found");
    }
}
