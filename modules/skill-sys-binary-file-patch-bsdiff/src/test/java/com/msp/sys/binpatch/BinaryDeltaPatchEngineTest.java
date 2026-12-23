package com.msp.sys.binpatch;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class BinaryDeltaPatchEngineTest {

    @Test
    void diffsAndAppliesBinaryPatchReusingUnchangedBlocks() {
        byte[] source = ("HEADER-0123456789-PAYLOAD-BLOCK-AAA-FOOTER-0123456789").getBytes(StandardCharsets.UTF_8);
        byte[] target = ("HEADER-0123456789-PAYLOAD-BLOCK-BBB-FOOTER-0123456789").getBytes(StandardCharsets.UTF_8);

        var patch = BinaryDeltaPatchEngine.diff(source, target);
        assertTrue(patch.operations().stream().anyMatch(op -> op instanceof BinaryDeltaPatchEngine.CopyOp));
        assertArrayEquals(target, BinaryDeltaPatchEngine.apply(source, patch));
    }

    @Test
    void handlesIdenticalAndEmptyTargets() {
        byte[] src = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        var same = BinaryDeltaPatchEngine.diff(src, src);
        assertEquals(1, same.operations().size());
        assertArrayEquals(src, BinaryDeltaPatchEngine.apply(src, same));

        var empty = BinaryDeltaPatchEngine.diff(src, new byte[0]);
        assertEquals(0, BinaryDeltaPatchEngine.apply(src, empty).length);
    }

    @Test
    void rejectsOutOfBoundsCopyOp() {
        var bad = new BinaryDeltaPatchEngine.BinaryPatch(10,
                java.util.List.of(new BinaryDeltaPatchEngine.CopyOp(0, 10)));
        assertThrows(IllegalArgumentException.class, () -> BinaryDeltaPatchEngine.apply(new byte[4], bad));
    }
}
