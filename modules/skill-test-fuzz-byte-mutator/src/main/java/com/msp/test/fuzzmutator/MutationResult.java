package com.msp.test.fuzzmutator;

import java.util.Arrays;

/**
 * Result of a single fuzzing mutation operation.
 */
public record MutationResult(byte[] data, MutationOp operation, long seed) {

    public MutationResult {
        data = data == null ? new byte[0] : Arrays.copyOf(data, data.length);
    }

    @Override
    public byte[] data() {
        return Arrays.copyOf(data, data.length);
    }
}
