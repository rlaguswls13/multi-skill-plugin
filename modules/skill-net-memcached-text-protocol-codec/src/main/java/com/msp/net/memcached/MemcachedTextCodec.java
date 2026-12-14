package com.msp.net.memcached;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 Memcached ASCII text protocol encoder and parser for storage ({@code set/add/replace}),
 * retrieval ({@code get/gets}), {@code delete}, and {@code VALUE ... END} response blocks.
 */
public final class MemcachedTextCodec {

    public record ValueItem(String key, int flags, byte[] data, Long casUnique) {
        public ValueItem {
            Objects.requireNonNull(key, "key");
            data = data.clone();
        }
    }

    private MemcachedTextCodec() {}

    public static byte[] encodeSet(String key, int flags, long exptimeSeconds, byte[] value) {
        validateKey(key);
        Objects.requireNonNull(value, "value");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String header = "set " + key + " " + flags + " " + exptimeSeconds + " " + value.length + "\r\n";
        out.writeBytes(header.getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(value);
        out.writeBytes("\r\n".getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }

    public static byte[] encodeGet(String... keys) {
        Objects.requireNonNull(keys, "keys");
        if (keys.length == 0) throw new IllegalArgumentException("At least one key is required");
        for (String k : keys) validateKey(k);
        return ("get " + String.join(" ", keys) + "\r\n").getBytes(StandardCharsets.US_ASCII);
    }

    public static byte[] encodeDelete(String key) {
        validateKey(key);
        return ("delete " + key + "\r\n").getBytes(StandardCharsets.US_ASCII);
    }

    public static List<ValueItem> parseGetResponse(byte[] response) {
        Objects.requireNonNull(response, "response");
        List<ValueItem> items = new ArrayList<>();
        int pos = 0;
        while (pos < response.length) {
            int crlf = findCrlf(response, pos);
            if (crlf < 0) throw new IllegalArgumentException("Missing CRLF in Memcached response");
            String line = new String(response, pos, crlf - pos, StandardCharsets.US_ASCII);
            pos = crlf + 2;
            if (line.equals("END")) break;
            if (line.startsWith("VALUE ")) {
                String[] parts = line.split(" ");
                if (parts.length < 4) throw new IllegalArgumentException("Malformed VALUE line: " + line);
                String key = parts[1];
                int flags = Integer.parseInt(parts[2]);
                int bytes = Integer.parseInt(parts[3]);
                Long cas = parts.length >= 5 ? Long.parseLong(parts[4]) : null;
                if (pos + bytes + 2 > response.length) throw new IllegalArgumentException("Truncated VALUE payload");
                byte[] payload = new byte[bytes];
                System.arraycopy(response, pos, payload, 0, bytes);
                pos += bytes + 2;
                items.add(new ValueItem(key, flags, payload, cas));
            } else {
                throw new IllegalArgumentException("Unexpected Memcached response line: " + line);
            }
        }
        return items;
    }

    private static void validateKey(String key) {
        if (key == null || key.isEmpty() || key.length() > 250 || key.chars().anyMatch(c -> c <= 0x20 || c == 0x7f)) {
            throw new IllegalArgumentException("Invalid Memcached key: " + key);
        }
    }

    private static int findCrlf(byte[] buf, int from) {
        for (int i = from; i < buf.length - 1; i++) {
            if (buf[i] == '\r' && buf[i + 1] == '\n') return i;
        }
        return -1;
    }
}
