package com.msp.bin.netstring;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 D. J. Bernstein Netstring ({@code <decimal-length>:<payload>,}) encoder and decoder.
 */
public final class NetstringCodec {

    private NetstringCodec() {}

    public static byte[] encode(byte[] payload) {
        Objects.requireNonNull(payload, "payload");
        byte[] prefix = (payload.length + ":").getBytes(StandardCharsets.US_ASCII);
        byte[] out = new byte[prefix.length + payload.length + 1];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(payload, 0, out, prefix.length, payload.length);
        out[out.length - 1] = ',';
        return out;
    }

    public static byte[] encodeAll(List<byte[]> payloads) {
        Objects.requireNonNull(payloads, "payloads");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : payloads) out.writeBytes(encode(p));
        return out.toByteArray();
    }

    public static List<byte[]> decodeAll(byte[] data) {
        Objects.requireNonNull(data, "data");
        List<byte[]> result = new ArrayList<>();
        int pos = 0;
        while (pos < data.length) {
            int colon = -1;
            for (int i = pos; i < data.length; i++) {
                if (data[i] == ':') { colon = i; break; }
            }
            if (colon <= pos) throw new IllegalArgumentException("Missing length prefix before ':' at " + pos);
            int len = Integer.parseInt(new String(data, pos, colon - pos, StandardCharsets.US_ASCII));
            if (len < 0) throw new IllegalArgumentException("Negative netstring length");
            int start = colon + 1;
            int end = start + len;
            if (end >= data.length || data[end] != ',') {
                throw new IllegalArgumentException("Missing trailing ',' or truncated payload at " + pos);
            }
            byte[] payload = new byte[len];
            System.arraycopy(data, start, payload, 0, len);
            result.add(payload);
            pos = end + 1;
        }
        return result;
    }
}
