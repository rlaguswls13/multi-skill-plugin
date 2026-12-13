package com.msp.graph.hungarian;

/**
 * Optimization objective for {@link HungarianAlgorithm}.
 */
public enum HungarianMode {
    /**
     * Find an assignment minimizing the sum of selected matrix entries.
     */
    MINIMIZE,
    /**
     * Find an assignment maximizing the sum of selected matrix entries.
     */
    MAXIMIZE
}
