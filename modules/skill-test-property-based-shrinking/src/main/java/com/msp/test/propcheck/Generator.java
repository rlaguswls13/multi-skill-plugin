package com.msp.test.propcheck;

import java.util.List;
import java.util.Random;

/**
 * Seedable value generator with deterministic failure-case shrinking support.
 *
 * @param <T> generated value type
 */
public interface Generator<T> {

    /**
     * Generates a random value using the supplied seeded {@link Random}.
     */
    T generate(Random random);

    /**
     * Produces candidate smaller values derived from {@code value}, ordered from
     * simplest/smallest to closest to {@code value}.
     */
    List<T> shrink(T value);
}
