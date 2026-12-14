package com.msp.http.byteranges;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 RFC 9110 {@code multipart/byteranges} HTTP 206 Partial Content builder and parser.
 */
public final class MultipartByteRangesCodec {

    public record ByteRangePart(long start, long end, long totalLength, String contentType, byte[] data) {
        public ByteRangePart {
            Objects.requireNonNull(contentType, "contentType");
            Objects.requireNonNull(data, "data");
            data = data.clone();
        }
    }

    private MultipartByteRangesCodec() {}

    public static String contentTypeHeader(String boundary) {
        Objects.requireNonNull(boundary, "boundary");
        if (boundary.isBlank()) throw new IllegalArgumentException("boundary must not be blank");
        return "multipart/byteranges; boundary=" + boundary;
    }

    public static byte[] encode(String boundary, List<ByteRangePart> parts) {
        Objects.requireNonNull(boundary, "boundary");
        Objects.requireNonNull(parts, "parts");
        if (boundary.isBlank()) throw new IllegalArgumentException("boundary must not be blank");
        if (parts.isEmpty()) throw new IllegalArgumentException("parts must not be empty");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (ByteRangePart part : parts) {
            String header = "--" + boundary + "\r\n"
                    + "Content-Type: " + part.contentType() + "\r\n"
                    + "Content-Range: bytes " + part.start() + "-" + part.end() + "/" + part.totalLength() + "\r\n"
                    + "\r\n";
            out.writeBytes(header.getBytes(StandardCharsets.US_ASCII));
            out.writeBytes(part.data());
            out.writeBytes("\r\n".getBytes(StandardCharsets.US_ASCII));
        }
        out.writeBytes(("--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }

    public static List<ByteRangePart> decode(String boundary, byte[] body) {
        Objects.requireNonNull(boundary, "boundary");
        Objects.requireNonNull(body, "body");
        String text = new String(body, StandardCharsets.ISO_8859_1);
        String delim = "--" + boundary;
        String[] rawParts = text.split(java.util.regex.Pattern.quote(delim), -1);
        List<ByteRangePart> result = new ArrayList<>();
        for (int i = 1; i < rawParts.length; i++) {
            String segment = rawParts[i];
            if (segment.startsWith("--")) break;
            if (segment.startsWith("\r\n")) segment = segment.substring(2);
            int headerEnd = segment.indexOf("\r\n\r\n");
            if (headerEnd < 0) throw new IllegalArgumentException("Malformed part headers");
            String headerBlock = segment.substring(0, headerEnd);
            String payloadStr = segment.substring(headerEnd + 4);
            if (payloadStr.endsWith("\r\n")) payloadStr = payloadStr.substring(0, payloadStr.length() - 2);

            String contentType = "application/octet-stream";
            long start = -1, end = -1, total = -1;
            for (String line : headerBlock.split("\r\n")) {
                int colon = line.indexOf(':');
                if (colon <= 0) continue;
                String name = line.substring(0, colon).trim().toLowerCase();
                String val = line.substring(colon + 1).trim();
                if (name.equals("content-type")) {
                    contentType = val;
                } else if (name.equals("content-range") && val.startsWith("bytes ")) {
                    String spec = val.substring(6).trim();
                    int slash = spec.indexOf('/');
                    int dash = spec.indexOf('-');
                    if (dash > 0 && slash > dash) {
                        start = Long.parseLong(spec.substring(0, dash));
                        end = Long.parseLong(spec.substring(dash + 1, slash));
                        total = Long.parseLong(spec.substring(slash + 1));
                    }
                }
            }
            if (start < 0 || end < start || total <= 0) {
                throw new IllegalArgumentException("Invalid or missing Content-Range header");
            }
            byte[] data = payloadStr.getBytes(StandardCharsets.ISO_8859_1);
            result.add(new ByteRangePart(start, end, total, contentType, data));
        }
        return result;
    }
}
