package com.msp.crypto.merkle;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 SHA-256 Merkle Tree builder and inclusion proof verifier.
 * Uses RFC 6962-style domain separation (0x00 prefix for leaves, 0x01 prefix for internal nodes)
 * to prevent second-preimage attacks, and duplicates the trailing node on odd-sized levels.
 */
public final class MerkleTree {

    private static final byte LEAF_PREFIX = 0x00;
    private static final byte NODE_PREFIX = 0x01;
    private static final HexFormat HEX = HexFormat.of();

    private final List<List<byte[]>> levels;

    private MerkleTree(List<List<byte[]>> levels) {
        this.levels = levels;
    }

    /**
     * Builds a Merkle tree from raw byte array leaves.
     */
    public static MerkleTree fromBytes(List<byte[]> leaves) {
        if (leaves == null || leaves.isEmpty()) {
            throw new IllegalArgumentException("leaves must not be null or empty");
        }

        List<byte[]> currentLevel = new ArrayList<>(leaves.size());
        for (byte[] leaf : leaves) {
            Objects.requireNonNull(leaf, "leaf must not be null");
            currentLevel.add(hashLeaf(leaf));
        }

        List<List<byte[]>> levels = new ArrayList<>();
        levels.add(List.copyOf(currentLevel));

        while (currentLevel.size() > 1) {
            List<byte[]> nextLevel = new ArrayList<>((currentLevel.size() + 1) / 2);
            for (int i = 0; i < currentLevel.size(); i += 2) {
                byte[] left = currentLevel.get(i);
                byte[] right = (i + 1 < currentLevel.size()) ? currentLevel.get(i + 1) : left;
                nextLevel.add(hashNode(left, right));
            }
            levels.add(List.copyOf(nextLevel));
            currentLevel = nextLevel;
        }

        return new MerkleTree(List.copyOf(levels));
    }

    /**
     * Builds a Merkle tree from UTF-8 string leaves.
     */
    public static MerkleTree fromStrings(List<String> leaves) {
        if (leaves == null || leaves.isEmpty()) {
            throw new IllegalArgumentException("leaves must not be null or empty");
        }
        List<byte[]> raw = new ArrayList<>(leaves.size());
        for (String leaf : leaves) {
            Objects.requireNonNull(leaf, "leaf must not be null");
            raw.add(leaf.getBytes(StandardCharsets.UTF_8));
        }
        return fromBytes(raw);
    }

    public byte[] root() {
        return levels.get(levels.size() - 1).get(0).clone();
    }

    public String rootHex() {
        return HEX.formatHex(levels.get(levels.size() - 1).get(0));
    }

    public int leafCount() {
        return levels.get(0).size();
    }

    public String leafHashHex(int index) {
        validateLeafIndex(index);
        return HEX.formatHex(levels.get(0).get(index));
    }

    /**
     * Generates an inclusion proof for the leaf at {@code index}.
     */
    public MerkleProof generateProof(int index) {
        validateLeafIndex(index);

        List<ProofStep> steps = new ArrayList<>();
        int currentIndex = index;

        for (int levelIdx = 0; levelIdx < levels.size() - 1; levelIdx++) {
            List<byte[]> level = levels.get(levelIdx);
            boolean isRightChild = (currentIndex % 2) == 1;
            int siblingIndex;
            ProofStep.Direction direction;

            if (isRightChild) {
                siblingIndex = currentIndex - 1;
                direction = ProofStep.Direction.LEFT;
            } else {
                siblingIndex = (currentIndex + 1 < level.size()) ? currentIndex + 1 : currentIndex;
                direction = ProofStep.Direction.RIGHT;
            }

            steps.add(new ProofStep(HEX.formatHex(level.get(siblingIndex)), direction));
            currentIndex /= 2;
        }

        return new MerkleProof(index, leafHashHex(index), steps, rootHex());
    }

    /**
     * Verifies that {@code leafData} is included in the Merkle tree with {@code expectedRootHex}.
     */
    public static boolean verifyProof(byte[] leafData, MerkleProof proof, String expectedRootHex) {
        if (leafData == null || proof == null || expectedRootHex == null || expectedRootHex.length() != 64) {
            return false;
        }
        byte[] expectedRoot;
        try {
            expectedRoot = HEX.parseHex(expectedRootHex);
        } catch (IllegalArgumentException e) {
            return false;
        }

        byte[] currentHash = hashLeaf(leafData);
        for (ProofStep step : proof.steps()) {
            byte[] sibling;
            try {
                sibling = HEX.parseHex(step.siblingHashHex());
            } catch (IllegalArgumentException e) {
                return false;
            }
            if (step.direction() == ProofStep.Direction.LEFT) {
                currentHash = hashNode(sibling, currentHash);
            } else {
                currentHash = hashNode(currentHash, sibling);
            }
        }
        return MessageDigest.isEqual(currentHash, expectedRoot);
    }

    /**
     * Verifies that a UTF-8 string leaf is included in the Merkle tree with {@code expectedRootHex}.
     */
    public static boolean verifyProof(String leafData, MerkleProof proof, String expectedRootHex) {
        if (leafData == null) {
            return false;
        }
        return verifyProof(leafData.getBytes(StandardCharsets.UTF_8), proof, expectedRootHex);
    }

    static byte[] hashLeaf(byte[] data) {
        MessageDigest digest = sha256();
        digest.update(LEAF_PREFIX);
        digest.update(data);
        return digest.digest();
    }

    static byte[] hashNode(byte[] left, byte[] right) {
        MessageDigest digest = sha256();
        digest.update(NODE_PREFIX);
        digest.update(left);
        digest.update(right);
        return digest.digest();
    }

    private void validateLeafIndex(int index) {
        if (index < 0 || index >= leafCount()) {
            throw new IndexOutOfBoundsException("Leaf index " + index + " out of bounds for " + leafCount());
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
