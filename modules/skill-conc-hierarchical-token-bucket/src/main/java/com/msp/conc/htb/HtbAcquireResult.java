package com.msp.conc.htb;

/**
 * Detailed outcome of an acquisition attempt against a {@link HierarchicalTokenBucket}.
 */
public enum HtbAcquireResult {
    /** Satisfied directly from the target node's own guaranteed token pool. */
    ACCEPTED_GUARANTEED,
    /** Satisfied by borrowing surplus guaranteed capacity from an ancestor node. */
    ACCEPTED_BORROWED,
    /** Rejected because the target node or an ancestor lacked sufficient ceiling tokens. */
    REJECTED_CEILING,
    /** Rejected because the node exhausted its guaranteed pool and ancestors had insufficient borrowable tokens. */
    REJECTED_NO_BORROW_CAPACITY;

    public boolean isAccepted() {
        return this == ACCEPTED_GUARANTEED || this == ACCEPTED_BORROWED;
    }
}
