package com.msp.crypto.timingsafe;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;

/**
 * Constant-time equality comparisons resistant to timing side-channel attacks (Pure Java 21).
 */
public final class TimingSafeComparator {

    private TimingSafeComparator() {
    }

    public static boolean equals(byte[] a, byte[] b) {
        if (a == null || b == null) {
            return a == b;
        }
        int diff = a.length ^ b.length;
        int maxLen = Math.max(a.length, b.length);
        for (int i = 0; i < maxLen; i++) {
            byte ba = i < a.length ? a[i] : 0;
            byte bb = i < b.length ? b[i] : 0;
            diff |= (ba ^ bb);
        }
        return diff == 0;
    }

    public static boolean equals(char[] a, char[] b) {
        if (a == null || b == null) {
            return a == b;
        }
        int diff = a.length ^ b.length;
        int maxLen = Math.max(a.length, b.length);
        for (int i = 0; i < maxLen; i++) {
            char ca = i < a.length ? a[i] : 0;
            char cb = i < b.length ? b[i] : 0;
            diff |= (ca ^ cb);
        }
        return diff == 0;
    }

    public static boolean equalsUtf8(String a, String b) {
        if (a == null || b == null) {
            return a == b;
        }
        return equals(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public static boolean equalsHex(String hexA, String hexB) {
        if (hexA == null || hexB == null) {
            return hexA == hexB;
        }
        try {
            byte[] ba = HexFormat.of().parseHex(hexA.trim());
            byte[] bb = HexFormat.of().parseHex(hexB.trim());
            return equals(ba, bb);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static void wipe(byte[] secret) {
        if (secret != null) {
            Arrays.fill(secret, (byte) 0);
        }
    }

    public static void wipe(char[] secret) {
        if (secret != null) {
            Arrays.fill(secret, '\0');
        }
    }
}
