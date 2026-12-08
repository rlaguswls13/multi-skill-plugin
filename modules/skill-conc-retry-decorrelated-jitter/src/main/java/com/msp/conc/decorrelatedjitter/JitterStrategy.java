package com.msp.conc.decorrelatedjitter;

/**
 * AWS Architecture Blog retry jitter strategies.
 */
public enum JitterStrategy {
    /**
     * {@code sleep = min(cap, random_between(base, prev * multiplier))} (default multiplier = 3).
     */
    DECORRELATED,

    /**
     * {@code temp = min(cap, base * 2^attempt); sleep = random_between(0, temp)}.
     */
    FULL,

    /**
     * {@code temp = min(cap, base * 2^attempt); sleep = temp / 2 + random_between(0, temp / 2)}.
     */
    EQUAL
}
