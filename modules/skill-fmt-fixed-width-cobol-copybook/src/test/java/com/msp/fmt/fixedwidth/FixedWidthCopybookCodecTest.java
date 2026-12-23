package com.msp.fmt.fixedwidth;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FixedWidthCopybookCodecTest {

    @Test
    void formatsAndParsesFixedWidthBankingRecord() {
        var codec = new FixedWidthCopybookCodec(List.of(
                new FixedWidthCopybookCodec.FieldSpec("txCode", 4, FixedWidthCopybookCodec.Align.LEFT, ' '),
                new FixedWidthCopybookCodec.FieldSpec("amount", 8, FixedWidthCopybookCodec.Align.RIGHT, '0'),
                new FixedWidthCopybookCodec.FieldSpec("currency", 3, FixedWidthCopybookCodec.Align.LEFT, ' ')
        ));
        String line = codec.format(Map.of("txCode", "PAY", "amount", "12500", "currency", "KRW"));
        assertEquals("PAY 00012500KRW", line);

        var parsed = codec.parse(line);
        assertEquals("PAY", parsed.get("txCode"));
        assertEquals("12500", parsed.get("amount"));
        assertEquals("KRW", parsed.get("currency"));
    }

    @Test
    void rejectsOverflowingFieldValue() {
        var codec = new FixedWidthCopybookCodec(List.of(
                new FixedWidthCopybookCodec.FieldSpec("code", 2, FixedWidthCopybookCodec.Align.LEFT, ' ')));
        assertThrows(IllegalArgumentException.class, () -> codec.format(Map.of("code", "TOOLONG")));
    }

    @Test
    void rejectsTruncatedRecordLine() {
        var codec = new FixedWidthCopybookCodec(List.of(
                new FixedWidthCopybookCodec.FieldSpec("code", 5, FixedWidthCopybookCodec.Align.LEFT, ' ')));
        assertThrows(IllegalArgumentException.class, () -> codec.parse("AB"));
    }
}
