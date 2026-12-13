package com.msp.bin.uuxx;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 legacy UUEncode and XXEncode binary-to-text codec supporting standard
 * {@code begin <mode> <filename> ... end} framing and 45-byte line-length encoding.
 * <ul>
 *     <li><b>UUEncode</b>: POSIX-safe {@code '`'} (ASCII 96) zero encoding; decoder accepts both {@code '`'} and {@code ' '} as zero.</li>
 *     <li><b>XXEncode</b>: EBCDIC-safe 64-character alphabet {@code +-0-9A-Za-z} with {@code '+'} zero-length terminator.</li>
 * </ul>
 * <p>Always emits deterministic {@code \n} line endings and accepts both {@code \n} and {@code \r\n} on decode.</p>
 */
public final class UuXxCodec {

    private static final int MAX_BYTES_PER_LINE = 45;
    private static final String DEFAULT_MODE = "644";

    private static final char[] XX_ENC =
            "+-0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();
    private static final int[] XX_DEC = new int[128];

    static {
        Arrays.fill(XX_DEC, -1);
        for (int i = 0; i < XX_ENC.length; i++) {
            XX_DEC[XX_ENC[i]] = i;
        }
    }

    private UuXxCodec() {
    }

    /**
     * Decoded UUEncode/XXEncode payload together with its {@code begin} header metadata.
     */
    public record DecodedFile(String filename, String mode, byte[] data) {
        public DecodedFile {
            Objects.requireNonNull(filename, "filename must not be null");
            Objects.requireNonNull(mode, "mode must not be null");
            Objects.requireNonNull(data, "data must not be null");
            data = data.clone();
        }

        @Override
        public byte[] data() {
            return data.clone();
        }
    }

    // -------------------------------------------------------------------------
    // UUEncode
    // -------------------------------------------------------------------------

    /**
     * Encodes binary data into UUEncode format with default POSIX mode {@code 644}.
     */
    public static String encodeUu(byte[] data, String filename) {
        return encodeUu(data, filename, DEFAULT_MODE);
    }

    /**
     * Encodes binary data into UUEncode format with the specified POSIX file mode and filename.
     */
    public static String encodeUu(byte[] data, String filename, String mode) {
        return encodeInternal(data, filename, mode, false);
    }

    /**
     * Decodes a UUEncode formatted string into its header metadata and raw binary payload.
     */
    public static DecodedFile decodeUu(String encoded) {
        return decodeInternal(encoded, false);
    }

    /**
     * Decodes a UUEncode formatted string and returns only the raw binary payload.
     */
    public static byte[] decodeUuBytes(String encoded) {
        return decodeUu(encoded).data();
    }

    // -------------------------------------------------------------------------
    // XXEncode
    // -------------------------------------------------------------------------

    /**
     * Encodes binary data into XXEncode format with default POSIX mode {@code 644}.
     */
    public static String encodeXx(byte[] data, String filename) {
        return encodeXx(data, filename, DEFAULT_MODE);
    }

    /**
     * Encodes binary data into XXEncode format with the specified POSIX file mode and filename.
     */
    public static String encodeXx(byte[] data, String filename, String mode) {
        return encodeInternal(data, filename, mode, true);
    }

    /**
     * Decodes an XXEncode formatted string into its header metadata and raw binary payload.
     */
    public static DecodedFile decodeXx(String encoded) {
        return decodeInternal(encoded, true);
    }

    /**
     * Decodes an XXEncode formatted string and returns only the raw binary payload.
     */
    public static byte[] decodeXxBytes(String encoded) {
        return decodeXx(encoded).data();
    }

    // -------------------------------------------------------------------------
    // Shared Implementation
    // -------------------------------------------------------------------------

    private static String encodeInternal(byte[] data, String filename, String mode, boolean xxMode) {
        Objects.requireNonNull(data, "data must not be null");
        validateHeaderToken(filename, "filename");
        validateHeaderToken(mode, "mode");
        if (mode.indexOf(' ') >= 0) {
            throw new IllegalArgumentException("mode must not contain spaces: '" + mode + "'");
        }

        StringBuilder sb = new StringBuilder((data.length * 4) / 3 + 64);
        sb.append("begin ").append(mode).append(' ').append(filename).append('\n');

        int offset = 0;
        while (offset < data.length) {
            int lineLen = Math.min(MAX_BYTES_PER_LINE, data.length - offset);
            sb.append(encodeSixBit(lineLen, xxMode));
            for (int i = 0; i < lineLen; i += 3) {
                int b0 = data[offset + i] & 0xFF;
                int b1 = (i + 1 < lineLen) ? (data[offset + i + 1] & 0xFF) : 0;
                int b2 = (i + 2 < lineLen) ? (data[offset + i + 2] & 0xFF) : 0;
                int triple = (b0 << 16) | (b1 << 8) | b2;
                sb.append(encodeSixBit((triple >>> 18) & 0x3F, xxMode));
                sb.append(encodeSixBit((triple >>> 12) & 0x3F, xxMode));
                sb.append(encodeSixBit((triple >>> 6) & 0x3F, xxMode));
                sb.append(encodeSixBit(triple & 0x3F, xxMode));
            }
            sb.append('\n');
            offset += lineLen;
        }

        sb.append(encodeSixBit(0, xxMode)).append('\n');
        sb.append("end\n");
        return sb.toString();
    }

    private static DecodedFile decodeInternal(String encoded, boolean xxMode) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        String[] lines = encoded.split("\r?\n", -1);

        int idx = 0;
        while (idx < lines.length && lines[idx].isEmpty()) {
            idx++;
        }
        if (idx >= lines.length || !lines[idx].startsWith("begin ")) {
            throw new IllegalArgumentException("Missing 'begin <mode> <filename>' header");
        }
        String headerRest = lines[idx].substring("begin ".length());
        int spaceIdx = headerRest.indexOf(' ');
        if (spaceIdx <= 0 || spaceIdx == headerRest.length() - 1) {
            throw new IllegalArgumentException("Malformed 'begin' header: " + lines[idx]);
        }
        String mode = headerRest.substring(0, spaceIdx);
        String filename = headerRest.substring(spaceIdx + 1);
        idx++;

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean sawZeroTerminator = false;
        boolean sawEnd = false;

        while (idx < lines.length) {
            String line = lines[idx++];
            if (line.equals("end")) {
                sawEnd = true;
                break;
            }
            if (sawZeroTerminator) {
                throw new IllegalArgumentException("Expected 'end' after zero-length terminator line, got: " + line);
            }
            if (line.isEmpty()) {
                // Legacy UUEncode files occasionally represent a zero-length space line as empty after trimming
                if (!xxMode) {
                    sawZeroTerminator = true;
                    continue;
                }
                throw new IllegalArgumentException("Unexpected empty line inside XXEncode body");
            }
            int lineLen = decodeSixBit(line.charAt(0), xxMode);
            if (lineLen == 0) {
                sawZeroTerminator = true;
                continue;
            }
            if (lineLen > MAX_BYTES_PER_LINE) {
                throw new IllegalArgumentException("Encoded line length exceeds 45 bytes: " + lineLen);
            }
            int requiredChars = ((lineLen + 2) / 3) * 4;
            if (line.length() - 1 < requiredChars) {
                throw new IllegalArgumentException(
                        "Truncated encoded line: expected at least " + requiredChars + " chars, got " + (line.length() - 1));
            }
            int emitted = 0;
            int pos = 1;
            while (emitted < lineLen) {
                int c0 = decodeSixBit(line.charAt(pos++), xxMode);
                int c1 = decodeSixBit(line.charAt(pos++), xxMode);
                int c2 = decodeSixBit(line.charAt(pos++), xxMode);
                int c3 = decodeSixBit(line.charAt(pos++), xxMode);
                int triple = (c0 << 18) | (c1 << 12) | (c2 << 6) | c3;
                out.write((triple >>> 16) & 0xFF);
                emitted++;
                if (emitted < lineLen) {
                    out.write((triple >>> 8) & 0xFF);
                    emitted++;
                }
                if (emitted < lineLen) {
                    out.write(triple & 0xFF);
                    emitted++;
                }
            }
        }

        if (!sawEnd) {
            throw new IllegalArgumentException("Missing 'end' trailer in encoded stream");
        }
        return new DecodedFile(filename, mode, out.toByteArray());
    }

    private static void validateHeaderToken(String value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty");
        }
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException(name + " must not contain line breaks");
        }
    }

    private static char encodeSixBit(int v, boolean xxMode) {
        if (xxMode) {
            return XX_ENC[v & 0x3F];
        }
        return (v == 0) ? '`' : (char) ((v & 0x3F) + 32);
    }

    private static int decodeSixBit(char ch, boolean xxMode) {
        if (xxMode) {
            if (ch >= 128 || XX_DEC[ch] < 0) {
                throw new IllegalArgumentException("Invalid XXEncode character: '" + ch + "'");
            }
            return XX_DEC[ch];
        }
        if (ch == '`' || ch == ' ') {
            return 0;
        }
        if (ch >= 33 && ch <= 95) {
            return ch - 32;
        }
        throw new IllegalArgumentException("Invalid UUEncode character: '" + ch + "'");
    }
}
