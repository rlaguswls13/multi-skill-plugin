package com.msp.crypto.merkle;

import java.util.Objects;

/**
 * Single sibling hash step along a Merkle inclusion proof path.
 *
 * @param siblingHashHex lowercase 64-character SHA-256 hex digest of the sibling node
 * @param direction      which side the sibling sits on relative to the current hash ({@link Direction#LEFT} or {@link Direction#RIGHT})
 */
public record ProofStep(String siblingHashHex, Direction direction) {

    public enum Direction {
        LEFT,
        RIGHT
    }

    public ProofStep {
        if (siblingHashHex == null || siblingHashHex.length() != 64) {
            throw new IllegalArgumentException("siblingHashHex must be a 64-char hex string");
        }
        Objects.requireNonNull(direction, "direction must not be null");
    }
}
