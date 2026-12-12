package com.msp.test.fuzzmutator;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ByteFuzzMutatorTest {

    @Test
    void flipBitChangesExactlyOneBitWithoutMutatingOriginal() {
        byte[] original = "HELLO-WORLD".getBytes(StandardCharsets.UTF_8);
        byte[] snapshot = Arrays.copyOf(original, original.length);
        ByteFuzzMutator mutator = ByteFuzzMutator.withSeed(42L);

        byte[] mutated = mutator.flipBit(original);

        assertArrayEquals(snapshot, original, "original array must remain unmodified");
        assertEquals(original.length, mutated.length);

        int differingBits = 0;
        for (int i = 0; i < original.length; i++) {
            differingBits += Integer.bitCount((original[i] ^ mutated[i]) & 0xFF);
        }
        assertEquals(1, differingBits);
    }

    @Test
    void insertAndDeleteAdjustByteArrayLengthCorrectly() {
        byte[] original = new byte[]{10, 20, 30, 40};
        ByteFuzzMutator mutator = ByteFuzzMutator.withSeed(7L);

        byte[] inserted = mutator.insertByte(original);
        assertEquals(5, inserted.length);

        byte[] deleted = mutator.deleteByte(original);
        assertEquals(3, deleted.length);

        assertEquals(0, mutator.deleteByte(new byte[0]).length);
    }

    @Test
    void spliceBoundaryInjectsKnownBoundaryValues() {
        byte[] original = new byte[]{0x11, 0x22, 0x33, 0x44, 0x55};
        ByteFuzzMutator mutator = ByteFuzzMutator.withSeed(99L);
        Set<Byte> allowed = Set.of((byte) 0x00, (byte) 0xFF, (byte) 0x7F, (byte) 0x80);
        Set<Byte> observed = new HashSet<>();

        for (int i = 0; i < 40; i++) {
            byte[] mutated = mutator.spliceBoundary(original);
            assertEquals(original.length, mutated.length);
            int changedIdx = -1;
            for (int j = 0; j < original.length; j++) {
                if (original[j] != mutated[j]) {
                    changedIdx = j;
                    break;
                }
            }
            assertTrue(changedIdx >= 0);
            assertTrue(allowed.contains(mutated[changedIdx]));
            observed.add(mutated[changedIdx]);
        }
        assertEquals(allowed, observed, "all four boundary bytes should be observed over 40 splices");
    }

    @Test
    void crossoverCombinesPrefixOfParentAAndSuffixOfParentB() {
        byte[] parentA = "AAAAAA".getBytes(StandardCharsets.UTF_8);
        byte[] parentB = "BBBBBB".getBytes(StandardCharsets.UTF_8);
        ByteFuzzMutator mutator = ByteFuzzMutator.withSeed(1234L);

        boolean sawMixed = false;
        for (int i = 0; i < 20; i++) {
            byte[] child = mutator.crossover(parentA, parentB);
            boolean hasA = false;
            boolean hasB = false;
            for (byte b : child) {
                if (b == 'A') hasA = true;
                if (b == 'B') hasB = true;
            }
            if (hasA && hasB) {
                sawMixed = true;
            }
        }
        assertTrue(sawMixed, "crossover should combine bytes from both parents");
    }

    @Test
    void sameSeedProducesIdenticalMutationSequenceAndCorpus() {
        byte[] seedInput = "{\"user\":\"alice\",\"id\":1}".getBytes(StandardCharsets.UTF_8);
        ByteFuzzMutator m1 = ByteFuzzMutator.withSeed(202607L);
        ByteFuzzMutator m2 = ByteFuzzMutator.withSeed(202607L);

        List<byte[]> corpus1 = m1.generateCorpus(seedInput, 15);
        List<byte[]> corpus2 = m2.generateCorpus(seedInput, 15);

        assertEquals(15, corpus1.size());
        for (int i = 0; i < 15; i++) {
            assertArrayEquals(corpus1.get(i), corpus2.get(i));
        }

        byte[] havoc1 = m1.mutateHavoc(seedInput, 5);
        byte[] havoc2 = m2.mutateHavoc(seedInput, 5);
        assertArrayEquals(havoc1, havoc2);
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ByteFuzzMutator.withSeed(1L, 0));
        ByteFuzzMutator mutator = ByteFuzzMutator.withSeed(1L, 4);
        assertThrows(IllegalArgumentException.class, () -> mutator.mutateHavoc(new byte[]{1}, -1));
        assertThrows(NullPointerException.class, () -> mutator.mutate(null));
        // Max length cap respected on insert
        byte[] capped = mutator.insertByte(new byte[]{1, 2, 3, 4});
        assertEquals(4, capped.length);
    }
}
