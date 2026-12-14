package com.msp.http.formcodec;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Strict WHATWG / RFC 1866 {@code application/x-www-form-urlencoded} encoder and decoder
 * that preserves insertion order, supports multi-valued keys, and rejects invalid percent escapes.
 */
public final class FormUrlEncodedCodec {

    private FormUrlEncodedCodec() {}

    public static String encode(Map<String, List<String>> params) {
        Objects.requireNonNull(params, "params");
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, List<String>> entry : params.entrySet()) {
            String key = encodeComponent(Objects.requireNonNull(entry.getKey(), "key"));
            List<String> values = entry.getValue();
            if (values == null || values.isEmpty()) continue;
            for (String val : values) {
                if (!first) sb.append('&');
                first = false;
                sb.append(key).append('=').append(encodeComponent(val == null ? "" : val));
            }
        }
        return sb.toString();
    }

    public static String encodeSingle(Map<String, String> params) {
        Objects.requireNonNull(params, "params");
        Map<String, List<String>> multi = new LinkedHashMap<>();
        params.forEach((k, v) -> multi.put(k, List.of(v == null ? "" : v)));
        return encode(multi);
    }

    public static Map<String, List<String>> decode(String body) {
        Objects.requireNonNull(body, "body");
        Map<String, List<String>> result = new LinkedHashMap<>();
        if (body.isEmpty()) return result;
        String[] pairs = body.split("&", -1);
        for (String pair : pairs) {
            if (pair.isEmpty()) {
                throw new IllegalArgumentException("Empty form pair encountered in strict mode");
            }
            int eq = pair.indexOf('=');
            String rawKey = eq >= 0 ? pair.substring(0, eq) : pair;
            String rawVal = eq >= 0 ? pair.substring(eq + 1) : "";
            String key = decodeComponent(rawKey);
            String val = decodeComponent(rawVal);
            result.computeIfAbsent(key, k -> new ArrayList<>()).add(val);
        }
        return result;
    }

    public static String encodeComponent(String s) {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length);
        for (byte b : bytes) {
            int c = b & 0xff;
            if (c == ' ') {
                sb.append('+');
            } else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '*' || c == '-' || c == '.' || c == '_') {
                sb.append((char) c);
            } else {
                sb.append('%')
                  .append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)))
                  .append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    public static String decodeComponent(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '+') {
                out.write(' ');
            } else if (c == '%') {
                if (i + 2 >= s.length()) {
                    throw new IllegalArgumentException("Truncated percent-encoding at index " + i);
                }
                int hi = Character.digit(s.charAt(i + 1), 16);
                int lo = Character.digit(s.charAt(i + 2), 16);
                if (hi < 0 || lo < 0) {
                    throw new IllegalArgumentException("Invalid hex escape at index " + i);
                }
                out.write((hi << 4) | lo);
                i += 2;
            } else {
                byte[] utf8 = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                out.writeBytes(utf8);
            }
        }
        return out.toString(StandardCharsets.UTF_8);
    }
}
