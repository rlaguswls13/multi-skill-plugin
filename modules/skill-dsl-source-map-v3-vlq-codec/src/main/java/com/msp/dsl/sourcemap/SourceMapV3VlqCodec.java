package com.msp.dsl.sourcemap;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java Source Map v3 Base64-VLQ (Variable-Length Quantity) encoder and decoder.
 */
public final class SourceMapV3VlqCodec {

    private static final String B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    private static final int[] B64_DEC = new int[128];

    static {
        java.util.Arrays.fill(B64_DEC, -1);
        for (int i = 0; i < B64.length(); i++) {
            B64_DEC[B64.charAt(i)] = i;
        }
    }

    private SourceMapV3VlqCodec() {
    }

    public static String encodeSigned(int value) {
        int vlq = value < 0 ? ((-value) << 1) | 1 : (value << 1);
        StringBuilder sb = new StringBuilder();
        do {
            int digit = vlq & 0x1F;
            vlq >>>= 5;
            if (vlq > 0) {
                digit |= 0x20; // continuation bit
            }
            sb.append(B64.charAt(digit));
        } while (vlq > 0);
        return sb.toString();
    }

    public static String encodeSegment(int... values) {
        if (values == null) throw new IllegalArgumentException("values null");
        StringBuilder sb = new StringBuilder();
        for (int v : values) {
            sb.append(encodeSigned(v));
        }
        return sb.toString();
    }

    public static int[] decodeSegment(String encoded) {
        if (encoded == null) throw new IllegalArgumentException("encoded null");
        List<Integer> out = new ArrayList<>();
        int i = 0;
        while (i < encoded.length()) {
            int result = 0;
            int shift = 0;
            boolean continuation;
            do {
                if (i >= encoded.length()) {
                    throw new IllegalArgumentException("Truncated Base64-VLQ sequence");
                }
                char c = encoded.charAt(i++);
                int digit = (c < 128) ? B64_DEC[c] : -1;
                if (digit < 0) {
                    throw new IllegalArgumentException("Invalid Base64-VLQ char: " + c);
                }
                continuation = (digit & 0x20) != 0;
                result |= (digit & 0x1F) << shift;
                shift += 5;
            } while (continuation);

            boolean negative = (result & 1) == 1;
            int value = result >>> 1;
            out.add(negative ? -value : value);
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }
}
