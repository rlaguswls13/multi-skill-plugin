package com.msp.bin.fletcher;

import java.util.Objects;

/**
 * Pure Java Adler-32 (RFC 1950), Fletcher-16, and Fletcher-32 checksum calculators.
 */
public final class AdlerFletcherChecksum {

    private AdlerFletcherChecksum() {
    }

    public static long adler32(byte[] data) {
        Objects.requireNonNull(data, "data");
        long s1 = 1L;
        long s2 = 0L;
        for (byte b : data) {
            s1 = (s1 + (b & 0xFF)) % 65521L;
            s2 = (s2 + s1) % 65521L;
        }
        return (s2 << 16) | s1;
    }

    public static int fletcher16(byte[] data) {
        Objects.requireNonNull(data, "data");
        int sum1 = 0;
        int sum2 = 0;
        for (byte b : data) {
            sum1 = (sum1 + (b & 0xFF)) % 255;
            sum2 = (sum2 + sum1) % 255;
        }
        return (sum2 << 8) | sum1;
    }

    public static long fletcher32(byte[] data) {
        Objects.requireNonNull(data, "data");
        long sum1 = 0;
        long sum2 = 0;
        for (int i = 0; i < data.length; i += 2) {
            int word = (data[i] & 0xFF);
            if (i + 1 < data.length) {
                word |= (data[i + 1] & 0xFF) << 8;
            }
            sum1 = (sum1 + word) % 65535L;
            sum2 = (sum2 + sum1) % 65535L;
        }
        return (sum2 << 16) | sum1;
    }
}
