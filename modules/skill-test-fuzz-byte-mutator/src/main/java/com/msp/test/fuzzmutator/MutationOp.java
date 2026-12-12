package com.msp.test.fuzzmutator;

/**
 * Supported byte-level fuzzing mutation operators.
 */
public enum MutationOp {
    BIT_FLIP,
    BYTE_INSERT,
    BYTE_DELETE,
    BOUNDARY_SPLICE,
    CROSSOVER
}
