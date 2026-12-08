package com.msp.hexdump;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class HexDumpFormatterTest {

    @Test
    @DisplayName("Format ASCII text bytes into Hex Dump")
    void testFormatText() {
        byte[] bytes = "Hello, World!\n".getBytes(StandardCharsets.US_ASCII);
        String dump = HexDumpFormatter.format(bytes);

        assertTrue(dump.startsWith("00000000  "));
        assertTrue(dump.contains("48 65 6C 6C 6F 2C 20 57")); // "Hello, W"
        assertTrue(dump.contains("|Hello, World!.|")); // newline displayed as dot
    }

    @Test
    @DisplayName("Format multi-line binary payload with padding")
    void testMultilinePadding() {
        byte[] bytes = new byte[20];
        for (int i = 0; i < 20; i++) {
            bytes[i] = (byte) i;
        }

        String dump = HexDumpFormatter.format(bytes);
        String[] lines = dump.split("\n");
        assertEquals(2, lines.length);
        assertTrue(lines[0].startsWith("00000000  "));
        assertTrue(lines[1].startsWith("00000010  "));
    }

    @Test
    @DisplayName("Null and empty byte arrays return empty string")
    void testNullAndEmptyInput() {
        assertEquals("", HexDumpFormatter.format(null));
        assertEquals("", HexDumpFormatter.format(new byte[0]));
        assertEquals("", HexDumpFormatter.format(new byte[0], HexDumpOptions.standard()));
    }

    @Test
    @DisplayName("Null options with non-empty data throws NullPointerException")
    void testNullOptionsThrows() {
        assertThrows(NullPointerException.class, () -> HexDumpFormatter.format(new byte[]{0x01}, null));
    }

    @Test
    @DisplayName("Lowercase hex, disabled ASCII view, and disabled half-line grouping")
    void testCustomOptionsLowercaseNoAsciiNoGroup() {
        byte[] data = new byte[]{(byte) 0xAB, (byte) 0xCD, (byte) 0xEF, 0x01};
        HexDumpOptions opts = new HexDumpOptions(4, false, false, false);

        String dump = HexDumpFormatter.format(data, opts);
        assertEquals("00000000  ab cd ef 01 \n", dump);
        assertFalse(dump.contains("|"));
    }

    @Test
    @DisplayName("Printable ASCII boundaries and non-positive bytesPerLine clamping")
    void testAsciiBoundariesAndClampedBytesPerLine() {
        // 0x1F (non-printable), 0x20 (' '), 0x7E ('~'), 0x7F (DEL), 0xFF (unsigned 255)
        byte[] boundary = new byte[]{0x1F, 0x20, 0x7E, 0x7F, (byte) 0xFF};
        String dump = HexDumpFormatter.format(boundary, new HexDumpOptions(8, true, true, false));
        assertTrue(dump.contains("|. ~..|"));
        assertTrue(dump.contains("1F 20 7E 7F FF"));

        // bytesPerLine <= 0 is clamped to 1 byte per line
        String singleCol = HexDumpFormatter.format(new byte[]{0x41, 0x42}, new HexDumpOptions(0, true, true, false));
        String[] lines = singleCol.split("\n");
        assertEquals(2, lines.length);
        assertTrue(lines[0].contains("41 ") && lines[0].contains("|A|"));
        assertTrue(lines[1].startsWith("00000001  ") && lines[1].contains("42 ") && lines[1].contains("|B|"));
    }
}
