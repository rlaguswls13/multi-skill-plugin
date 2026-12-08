package com.msp.crypto.merkle;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MerkleTreeTest {

    @Test
    void buildsAndVerifiesEvenLeafTree() {
        List<String> leaves = List.of("tx-1", "tx-2", "tx-3", "tx-4");
        MerkleTree tree = MerkleTree.fromStrings(leaves);

        assertEquals(4, tree.leafCount());
        assertEquals(64, tree.rootHex().length());

        for (int i = 0; i < leaves.size(); i++) {
            MerkleProof proof = tree.generateProof(i);
            assertEquals(2, proof.steps().size());
            assertTrue(MerkleTree.verifyProof(leaves.get(i), proof, tree.rootHex()),
                    "Proof failed for even tree index " + i);
        }
    }

    @Test
    void buildsAndVerifiesOddLeafCounts() {
        for (int size : new int[]{3, 5, 7}) {
            List<String> leaves = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                leaves.add("event-" + i);
            }
            MerkleTree tree = MerkleTree.fromStrings(leaves);
            for (int i = 0; i < size; i++) {
                MerkleProof proof = tree.generateProof(i);
                assertTrue(MerkleTree.verifyProof(leaves.get(i), proof, tree.rootHex()),
                        "Proof failed for size=" + size + ", index=" + i);
            }
        }
    }

    @Test
    void handlesSingleLeafTree() {
        MerkleTree tree = MerkleTree.fromStrings(List.of("genesis"));
        MerkleProof proof = tree.generateProof(0);

        assertEquals(0, proof.steps().size());
        assertEquals(tree.leafHashHex(0), tree.rootHex());
        assertTrue(MerkleTree.verifyProof("genesis", proof, tree.rootHex()));
        assertFalse(MerkleTree.verifyProof("forged", proof, tree.rootHex()));
    }

    @Test
    void detectsTamperedLeafOrProofOrRoot() {
        List<String> leaves = List.of("alice:100", "bob:200", "charlie:300", "dave:400", "eve:500");
        MerkleTree tree = MerkleTree.fromStrings(leaves);
        MerkleProof proof = tree.generateProof(2);

        // Tampered leaf content
        assertFalse(MerkleTree.verifyProof("charlie:999", proof, tree.rootHex()));

        // Tampered direction in first step
        List<ProofStep> swappedSteps = new ArrayList<>(proof.steps());
        ProofStep first = swappedSteps.get(0);
        ProofStep.Direction flipped = first.direction() == ProofStep.Direction.LEFT
                ? ProofStep.Direction.RIGHT : ProofStep.Direction.LEFT;
        swappedSteps.set(0, new ProofStep(first.siblingHashHex(), flipped));
        MerkleProof tamperedDirectionProof = new MerkleProof(
                proof.leafIndex(), proof.leafHashHex(), swappedSteps, proof.rootHashHex());
        assertFalse(MerkleTree.verifyProof("charlie:300", tamperedDirectionProof, tree.rootHex()));

        // Wrong root
        String fakeRoot = "0".repeat(64);
        assertFalse(MerkleTree.verifyProof("charlie:300", proof, fakeRoot));
    }

    @Test
    void domainSeparationPreventsSecondPreimageAttack() {
        byte[] a = MerkleTree.hashLeaf("A".getBytes(StandardCharsets.UTF_8));
        byte[] b = MerkleTree.hashLeaf("B".getBytes(StandardCharsets.UTF_8));
        byte[] concatenated = new byte[a.length + b.length];
        System.arraycopy(a, 0, concatenated, 0, a.length);
        System.arraycopy(b, 0, concatenated, a.length, b.length);

        MerkleTree twoLeafTree = MerkleTree.fromStrings(List.of("A", "B"));
        MerkleTree forgedSingleLeafTree = MerkleTree.fromBytes(List.of(concatenated));

        assertNotEquals(twoLeafTree.rootHex(), forgedSingleLeafTree.rootHex(),
                "Domain separation must prevent internal node hash from matching a forged leaf hash");
        assertEquals(64, HexFormat.of().formatHex(twoLeafTree.root()).length());
    }

    @Test
    void rejectsEmptyInputAndOutOfBoundsIndex() {
        assertThrows(IllegalArgumentException.class, () -> MerkleTree.fromStrings(List.of()));
        assertThrows(IllegalArgumentException.class, () -> MerkleTree.fromBytes(null));

        MerkleTree tree = MerkleTree.fromStrings(List.of("a", "b"));
        assertThrows(IndexOutOfBoundsException.class, () -> tree.generateProof(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> tree.generateProof(2));
        assertFalse(MerkleTree.verifyProof((String) null, tree.generateProof(0), tree.rootHex()));
        assertFalse(MerkleTree.verifyProof("a", tree.generateProof(0), "not-a-valid-root"));
    }
}
