package com.msp.bin.sqids;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Reversible Sqids/Hashids-style integer ID obfuscator encoding one or more non-negative
 * {@code long} values into compact URL-safe strings with deterministic alphabet shuffling.
 */
public final class SqidsObfuscatorLite {

    public static final String DEFAULT_ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final char[] alphabet;
    private final int minLength;

    public SqidsObfuscatorLite(String alphabet, int minLength) {
        Objects.requireNonNull(alphabet, "alphabet must not be null");
        if (alphabet.length() < 8 || alphabet.chars().distinct().count() != alphabet.length()) {
            throw new IllegalArgumentException("alphabet must have at least 8 unique characters");
        }
        if (minLength < 0) {
            throw new IllegalArgumentException("minLength must be >= 0");
        }
        this.alphabet = alphabet.toCharArray();
        this.minLength = minLength;
    }

    public static SqidsObfuscatorLite defaultObfuscator() {
        return new SqidsObfuscatorLite(DEFAULT_ALPHABET, 0);
    }

    public String encode(long... numbers) {
        if (numbers == null || numbers.length == 0) return "";
        for (long n : numbers) {
            if (n < 0) throw new IllegalArgumentException("Numbers must be non-negative: " + n);
        }
        int offset = 0;
        for (int i = 0; i < numbers.length; i++) {
            offset += alphabet[(int) (numbers[i] % alphabet.length)] + i;
        }
        offset %= alphabet.length;
        char[] rotated = rotate(alphabet, offset);
        char prefix = rotated[0];
        StringBuilder sb = new StringBuilder();
        sb.append(prefix);

        for (int i = 0; i < numbers.length; i++) {
            char sep = rotated[0];
            char[] encAlpha = slice(rotated, 1, rotated.length);
            sb.append(toBase(numbers[i], encAlpha));
            if (i + 1 < numbers.length) {
                sb.append(sep);
                rotated = shuffle(rotated);
            }
        }
        if (sb.length() < minLength) {
            sb.append(rotated[0]);
            while (sb.length() < minLength) {
                rotated = shuffle(rotated);
                int need = Math.min(rotated.length, minLength - sb.length());
                sb.append(rotated, 0, need);
            }
        }
        return sb.toString();
    }

    public List<Long> decode(String id) {
        Objects.requireNonNull(id, "id must not be null");
        if (id.isEmpty()) return List.of();
        int prefixIdx = indexOf(alphabet, id.charAt(0));
        if (prefixIdx < 0) throw new IllegalArgumentException("Invalid character in ID");

        char[] rotated = rotate(alphabet, prefixIdx);
        String rest = id.substring(1);
        List<Long> result = new ArrayList<>();
        while (!rest.isEmpty()) {
            char sep = rotated[0];
            int sepIdx = rest.indexOf(sep);
            String chunk = sepIdx < 0 ? rest : rest.substring(0, sepIdx);
            if (chunk.isEmpty()) break;
            char[] encAlpha = slice(rotated, 1, rotated.length);
            result.add(fromBase(chunk, encAlpha));
            if (sepIdx < 0) break;
            rest = rest.substring(sepIdx + 1);
            rotated = shuffle(rotated);
        }
        return List.copyOf(result);
    }

    private static String toBase(long num, char[] alpha) {
        StringBuilder sb = new StringBuilder();
        long n = num;
        do {
            sb.append(alpha[(int) (n % alpha.length)]);
            n /= alpha.length;
        } while (n > 0);
        return sb.reverse().toString();
    }

    private static long fromBase(String s, char[] alpha) {
        long val = 0;
        for (int i = 0; i < s.length(); i++) {
            int idx = indexOf(alpha, s.charAt(i));
            if (idx < 0) throw new IllegalArgumentException("Invalid character in encoded chunk: " + s.charAt(i));
            val = val * alpha.length + idx;
        }
        return val;
    }

    private static char[] rotate(char[] src, int offset) {
        char[] out = new char[src.length];
        for (int i = 0; i < src.length; i++) {
            out[i] = src[(i + offset) % src.length];
        }
        return out;
    }

    private static char[] shuffle(char[] src) {
        char[] a = src.clone();
        for (int i = 0, j = a.length - 1; j > 0; i++, j--) {
            int r = (i * j + a[i] + a[j]) % a.length;
            char tmp = a[i];
            a[i] = a[r];
            a[r] = tmp;
        }
        return a;
    }

    private static char[] slice(char[] src, int from, int to) {
        char[] out = new char[to - from];
        System.arraycopy(src, from, out, 0, out.length);
        return out;
    }

    private static int indexOf(char[] arr, char c) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == c) return i;
        }
        return -1;
    }
}
