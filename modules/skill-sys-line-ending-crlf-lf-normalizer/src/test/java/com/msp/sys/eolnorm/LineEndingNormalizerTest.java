package com.msp.sys.eolnorm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LineEndingNormalizerTest {

    @Test
    void detectsLfCrlfMixedAndNone() {
        assertEquals(LineEndingNormalizer.LineEnding.LF, LineEndingNormalizer.detect("a\nb\n"));
        assertEquals(LineEndingNormalizer.LineEnding.CRLF, LineEndingNormalizer.detect("a\r\nb\r\n"));
        assertEquals(LineEndingNormalizer.LineEnding.MIXED, LineEndingNormalizer.detect("a\r\nb\nc"));
        assertEquals(LineEndingNormalizer.LineEnding.NONE, LineEndingNormalizer.detect("single-line"));
    }

    @Test
    void normalizesMixedEndingsToLfOrCrlf() {
        String mixed = "a\r\nb\rc\n";
        assertEquals("a\nb\nc\n", LineEndingNormalizer.normalize(mixed, LineEndingNormalizer.LineEnding.LF));
        assertEquals("a\r\nb\r\nc\r\n", LineEndingNormalizer.normalize(mixed, LineEndingNormalizer.LineEnding.CRLF));
    }

    @Test
    void rejectsInvalidTargetLineEnding() {
        assertThrows(IllegalArgumentException.class,
                () -> LineEndingNormalizer.normalize("a\nb", LineEndingNormalizer.LineEnding.MIXED));
    }
}
