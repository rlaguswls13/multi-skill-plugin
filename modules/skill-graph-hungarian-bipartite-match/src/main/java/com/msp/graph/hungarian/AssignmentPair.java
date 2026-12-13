package com.msp.graph.hungarian;

/**
 * Single assigned (row, col) pair with its original matrix value.
 */
public record AssignmentPair(int row, int col, double value) {
}
