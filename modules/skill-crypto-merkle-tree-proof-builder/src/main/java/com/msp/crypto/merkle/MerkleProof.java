package com.msp.crypto.merkle;

import java.util.List;
import java.util.Objects;

/**
 * Immutable Merkle inclusion proof for a single leaf.
 */
public record MerkleProof(
        int leafIndex,
        String leafHashHex,
        List<ProofStep> steps,
        String rootHashHex
) {
    public MerkleProof {
        if (leafIndex < 0) {
            throw new IllegalArgumentException("leafIndex must be >= 0");
        }
        Objects.requireNonNull(leafHashHex, "leafHashHex must not be null");
        Objects.requireNonNull(steps, "steps must not be null");
        Objects.requireNonNull(rootHashHex, "rootHashHex must not be null");
        steps = List.copyOf(steps);
    }
}
