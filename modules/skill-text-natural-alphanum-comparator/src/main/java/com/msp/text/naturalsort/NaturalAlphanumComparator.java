package com.msp.text.naturalsort;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Human-friendly natural alphanumeric {@link Comparator} that orders embedded unsigned
 * numeric chunks by mathematical value without integer overflow
 * (e.g. {@code item2 < item10}, {@code v1.2.0 < v1.10.0}).
 * <p>
 * Supports both case-sensitive and case-insensitive modes, deterministic leading-zero
 * tie-breaking ({@code item1 < item01 < item001}), and {@code null}-first ordering.
 */
public final class NaturalAlphanumComparator implements Comparator<String> {

    public static final NaturalAlphanumComparator CASE_SENSITIVE = new NaturalAlphanumComparator(true);
    public static final NaturalAlphanumComparator CASE_INSENSITIVE = new NaturalAlphanumComparator(false);

    private final boolean caseSensitive;

    private NaturalAlphanumComparator(boolean caseSensitive) {
        this.caseSensitive = caseSensitive;
    }

    public static NaturalAlphanumComparator caseSensitive() {
        return CASE_SENSITIVE;
    }

    public static NaturalAlphanumComparator caseInsensitive() {
        return CASE_INSENSITIVE;
    }

    /**
     * Returns a new list containing {@code items} sorted in natural case-sensitive order.
     */
    public static List<String> sort(Collection<String> items) {
        return sort(items, true);
    }

    /**
     * Returns a new list containing {@code items} sorted in natural order with configurable case sensitivity.
     */
    public static List<String> sort(Collection<String> items, boolean caseSensitive) {
        if (items == null) {
            throw new IllegalArgumentException("Items collection must not be null");
        }
        List<String> copy = new ArrayList<>(items);
        copy.sort(caseSensitive ? CASE_SENSITIVE : CASE_INSENSITIVE);
        return copy;
    }

    public boolean isCaseSensitive() {
        return caseSensitive;
    }

    @Override
    public int compare(String a, String b) {
        if (a == b) {
            return 0;
        }
        if (a == null) {
            return -1;
        }
        if (b == null) {
            return 1;
        }

        int lenA = a.length();
        int lenB = b.length();
        int i = 0;
        int j = 0;
        int leadingZeroTieBreaker = 0;
        int caseTieBreaker = 0;

        while (i < lenA && j < lenB) {
            char cA = a.charAt(i);
            char cB = b.charAt(j);

            if (isAsciiDigit(cA) && isAsciiDigit(cB)) {
                // Skip leading zeros
                int startA = i;
                while (i < lenA && a.charAt(i) == '0') {
                    i++;
                }
                int lzA = i - startA;
                int sigStartA = i;
                while (i < lenA && isAsciiDigit(a.charAt(i))) {
                    i++;
                }
                int sigLenA = i - sigStartA;

                int startB = j;
                while (j < lenB && b.charAt(j) == '0') {
                    j++;
                }
                int lzB = j - startB;
                int sigStartB = j;
                while (j < lenB && isAsciiDigit(b.charAt(j))) {
                    j++;
                }
                int sigLenB = j - sigStartB;

                // Compare by magnitude (number of significant digits)
                if (sigLenA != sigLenB) {
                    return Integer.compare(sigLenA, sigLenB);
                }

                // Same number of significant digits: compare digit-by-digit
                for (int k = 0; k < sigLenA; k++) {
                    char dA = a.charAt(sigStartA + k);
                    char dB = b.charAt(sigStartB + k);
                    if (dA != dB) {
                        return Character.compare(dA, dB);
                    }
                }

                // Numerically equal: defer leading-zero tie-break
                if (leadingZeroTieBreaker == 0 && lzA != lzB) {
                    leadingZeroTieBreaker = Integer.compare(lzA, lzB);
                }
            } else {
                char cmpA = caseSensitive ? cA : Character.toLowerCase(cA);
                char cmpB = caseSensitive ? cB : Character.toLowerCase(cB);
                if (cmpA != cmpB) {
                    return Character.compare(cmpA, cmpB);
                }
                if (!caseSensitive && caseTieBreaker == 0 && cA != cB) {
                    caseTieBreaker = Character.compare(cA, cB);
                }
                i++;
                j++;
            }
        }

        if (i < lenA) {
            return 1;
        }
        if (j < lenB) {
            return -1;
        }
        if (leadingZeroTieBreaker != 0) {
            return leadingZeroTieBreaker;
        }
        return caseTieBreaker;
    }

    private static boolean isAsciiDigit(char ch) {
        return ch >= '0' && ch <= '9';
    }
}
