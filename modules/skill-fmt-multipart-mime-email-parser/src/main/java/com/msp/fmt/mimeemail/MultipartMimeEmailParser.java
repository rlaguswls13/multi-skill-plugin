package com.msp.fmt.mimeemail;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 2046 multipart MIME email parser extracting top-level headers,
 * boundary parameters, and individual MIME body parts.
 */
public final class MultipartMimeEmailParser {

    public record MimePart(Map<String, String> headers, String body) {
        public MimePart {
            headers = Map.copyOf(headers);
            body = body == null ? "" : body;
        }
        public String contentType() { return headers.getOrDefault("content-type", "text/plain"); }
    }

    public record MimeMessage(Map<String, String> headers, List<MimePart> parts) {
        public MimeMessage {
            headers = Map.copyOf(headers);
            parts = List.copyOf(parts);
        }
    }

    private static final Pattern BOUNDARY_PATTERN = Pattern.compile("boundary\\s*=\\s*\"?([^\";\\s]+)\"?", Pattern.CASE_INSENSITIVE);

    private MultipartMimeEmailParser() {}

    public static MimeMessage parse(String rawEmail) {
        Objects.requireNonNull(rawEmail, "rawEmail");
        String norm = rawEmail.replace("\r\n", "\n");
        int split = norm.indexOf("\n\n");
        String headerBlock = split >= 0 ? norm.substring(0, split) : norm;
        String bodyBlock = split >= 0 ? norm.substring(split + 2) : "";

        Map<String, String> headers = parseHeaders(headerBlock);
        String ct = headers.getOrDefault("content-type", "text/plain");
        Matcher m = BOUNDARY_PATTERN.matcher(ct);
        if (!m.find()) {
            return new MimeMessage(headers, List.of(new MimePart(headers, bodyBlock)));
        }

        String boundary = m.group(1);
        String delim = "--" + boundary;
        String[] segments = bodyBlock.split(Pattern.quote(delim), -1);
        List<MimePart> parts = new ArrayList<>();
        for (int i = 1; i < segments.length; i++) {
            String seg = segments[i];
            if (seg.startsWith("--")) break;
            if (seg.startsWith("\n")) seg = seg.substring(1);
            if (seg.endsWith("\n")) seg = seg.substring(0, seg.length() - 1);
            int pSplit = seg.indexOf("\n\n");
            if (pSplit >= 0) {
                parts.add(new MimePart(parseHeaders(seg.substring(0, pSplit)), seg.substring(pSplit + 2)));
            } else {
                parts.add(new MimePart(Map.of(), seg));
            }
        }
        return new MimeMessage(headers, parts);
    }

    private static Map<String, String> parseHeaders(String block) {
        String unfolded = block.replaceAll("\n[ \t]+", " ");
        Map<String, String> headers = new LinkedHashMap<>();
        for (String line : unfolded.split("\n")) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT), line.substring(colon + 1).trim());
            }
        }
        return headers;
    }
}
