package com.msp.text.wordwrap;

/**
 * Word wrapping strategy.
 */
public enum WordWrapMode {
    /**
     * Optimal Knuth-Plass dynamic programming minimizing sum of squared slack penalties
     * across all non-final lines of each paragraph.
     */
    KNUTH_PLASS,
    /**
     * Fast left-to-right greedy wrapping that packs as many words as possible onto each line.
     */
    GREEDY
}
