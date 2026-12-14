package com.msp.http.chunked;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 RFC 9112 HTTP/1.1 {@code Transfer-Encoding: chunked} encoder and decoder,
 * supporting chunk extensions and trailing headers.
 */
public final class ChunkedTransferCodec {

    public record DecodedBody(byte[] payload, Map<String, String> trailers) {
        public DecodedBody {
            payload = payload.clone();
            trailers = Map.copyOf(trailers);
        }
    }

    private ChunkedTransferCodec() {}

    public static byte[] encode(byte[] data, int maxChunkSize) {
        return encode(data, maxChunkSize, Map.of());
    }

    public static byte[] encode(byte[] data, int maxChunkSize, Map<String, String> trailers) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(trailers, "trailers");
        if (maxChunkSize <= 0) throw new IllegalArgumentException("maxChunkSize must be positive");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int offset = 0;
        while (offset < data.length) {
            int len = Math.min(maxChunkSize, data.length - offset);
            out.writeBytes((Integer.toHexString(len) + "\r\n").getBytes(StandardCharsets.US_ASCII));
            out.write(data, offset, len);
            out.writeBytes("\r\n".getBytes(StandardCharsets.US_ASCII));
            offset += len;
        }
        out.writeBytes("0\r\n".getBytes(StandardCharsets.US_ASCII));
        for (Map.Entry<String, String> e : trailers.entrySet()) {
            out.writeBytes((e.getKey() + ": " + e.getValue() + "\r\n").getBytes(StandardCharsets.US_ASCII));
        }
        out.writeBytes("\r\n".getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }

    public static DecodedBody decode(byte[] chunked) {
        Objects.requireNonNull(chunked, "chunked");
        ByteArrayOutputStream payload = new ByteArrayOutputStream();
        Map<String, String> trailers = new LinkedHashMap<>();
        int pos = 0;
        while (true) {
            int lineEnd = findCrlf(chunked, pos);
            if (lineEnd < 0) throw new IllegalArgumentException("Missing CRLF after chunk size");
            String sizeLine = new String(chunked, pos, lineEnd - pos, StandardCharsets.US_ASCII);
            int semi = sizeLine.indexOf(';');
            String hexSize = (semi >= 0 ? sizeLine.substring(0, semi) : sizeLine).trim();
            int size;
            try {
                size = Integer.parseInt(hexSize, 16);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid chunk hex size: " + hexSize, e);
            }
            if (size < 0) throw new IllegalArgumentException("Negative chunk size");
            pos = lineEnd + 2;
            if (size == 0) {
                while (pos < chunked.length) {
                    int tEnd = findCrlf(chunked, pos);
                    if (tEnd < 0) throw new IllegalArgumentException("Unterminated trailer section");
                    if (tEnd == pos) {
                        pos += 2;
                        break;
                    }
                    String tLine = new String(chunked, pos, tEnd - pos, StandardCharsets.US_ASCII);
                    int colon = tLine.indexOf(':');
                    if (colon > 0) {
                        trailers.put(tLine.substring(0, colon).trim(), tLine.substring(colon + 1).trim());
                    }
                    pos = tEnd + 2;
                }
                break;
            }
            if (pos + size + 2 > chunked.length) {
                throw new IllegalArgumentException("Truncated chunk data");
            }
            payload.write(chunked, pos, size);
            pos += size;
            if (chunked[pos] != '\r' || chunked[pos + 1] != '\n') {
                throw new IllegalArgumentException("Missing CRLF after chunk payload");
            }
            pos += 2;
        }
        return new DecodedBody(payload.toByteArray(), trailers);
    }

    private static int findCrlf(byte[] buf, int from) {
        for (int i = from; i < buf.length - 1; i++) {
            if (buf[i] == '\r' && buf[i + 1] == '\n') return i;
        }
        return -1;
    }
}
