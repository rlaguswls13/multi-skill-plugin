package com.msp.fmt.unifieddiff;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UnifiedDiffPatchApplierTest {

    @Test
    void parsesAndAppliesUnifiedDiffCleanly() {
        String orig = "line1\nline2\nline3\nline4";
        String diff = """
                --- a/file.txt
                +++ b/file.txt
                @@ -1,4 +1,4 @@
                 line1
                -line2
                +line2-updated
                 line3
                 line4
                """;
        var patch = UnifiedDiffPatchApplier.parse(diff);
        assertEquals("a/file.txt", patch.oldFile());
        assertEquals(1, patch.hunks().size());
        assertEquals("line1\nline2-updated\nline3\nline4", UnifiedDiffPatchApplier.apply(orig, patch));
    }

    @Test
    void detectsContextMismatchAndRejectsPatch() {
        String diff = "@@ -1,2 +1,2 @@\n expected\n-old\n+new\n";
        var patch = UnifiedDiffPatchApplier.parse(diff);
        assertThrows(IllegalArgumentException.class,
                () -> UnifiedDiffPatchApplier.apply("different\nold", patch));
    }

    @Test
    void supportsAddingLinesInHunk() {
        String diff = "@@ -1,2 +1,3 @@\n a\n+inserted\n b\n";
        var patch = UnifiedDiffPatchApplier.parse(diff);
        assertEquals("a\ninserted\nb", UnifiedDiffPatchApplier.apply("a\nb", patch));
    }
}
