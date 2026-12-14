package com.msp.net.stomp;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 STOMP 1.2 frame encoder and decoder with header escaping/unescaping
 * and null-octet ({@code 0x00}) termination.
 */
public final class StompFrameCodec {

    public record StompFrame(String command, Map<String, String> headers, String body) {
        public StompFrame {
            Objects.requireNonNull(command, "command");
            headers = Map.copyOf(headers);
            body = body == null ? "" : body;
        }
    }

    private StompFrameCodec() {}

    public static byte[] encode(StompFrame frame) {
        Objects.requireNonNull(frame, "frame");
        StringBuilder sb = new StringBuilder();
        sb.append(frame.command()).append('\n');
        for (Map.Entry<String, String> e : frame.headers().entrySet()) {
            sb.append(escapeHeader(e.getKey())).append(':').append(escapeHeader(e.getValue())).append('\n');
        }
        sb.append('\n');
        sb.append(frame.body());
        sb.append('\0');
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static StompFrame decode(byte[] raw) {
        Objects.requireNonNull(raw, "raw");
        String text = new String(raw, StandardCharsets.UTF_8);
        int nul = text.indexOf('\0');
        if (nul < 0) throw new IllegalArgumentException("Missing STOMP null terminator");
        String content = text.substring(0, nul);
        int idx = 0;
        while (idx < content.length() && (content.charAt(idx) == '\n' || content.charAt(idx) == '\r')) idx++;
        content = content.substring(idx);
        int firstNl = content.indexOf('\n');
        if (firstNl < 0) throw new IllegalArgumentException("Missing STOMP command line");
        String command = content.substring(0, firstNl).replace("\r", "");
        String rest = content.substring(firstNl + 1);
        Map<String, String> headers = new LinkedHashMap<>();
        int pos = 0;
        while (pos < rest.length()) {
            int nl = rest.indexOf('\n', pos);
            if (nl < 0) break;
            String line = rest.substring(pos, nl).replace("\r", "");
            pos = nl + 1;
            if (line.isEmpty()) break;
            int colon = line.indexOf(':');
            if (colon > 0) {
                headers.putIfAbsent(unescapeHeader(line.substring(0, colon)), unescapeHeader(line.substring(colon + 1)));
            }
        }
        String body = pos <= rest.length() ? rest.substring(pos) : "";
        return new StompFrame(command, headers, body);
    }

    private static String escapeHeader(String s) {
        return s.replace("\\", "\\\\").replace("\r", "\\r").replace("\n", "\\n").replace(":", "\\c");
    }

    private static String unescapeHeader(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'r' -> sb.append('\r');
                    case 'n' -> sb.append('\n');
                    case 'c' -> sb.append(':');
                    case '\\' -> sb.append('\\');
                    default -> sb.append('\\').append(n);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
