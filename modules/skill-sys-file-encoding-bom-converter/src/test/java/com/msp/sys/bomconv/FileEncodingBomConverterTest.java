package com.msp.sys.bomconv;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class FileEncodingBomConverterTest {

    @Test
    void detectsAndStripsUtf8Bom() {
        byte[] withBom = FileEncodingBomConverter.convert("hello".getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8, StandardCharsets.UTF_8, true);
        assertEquals(FileEncodingBomConverter.BomType.UTF_8, FileEncodingBomConverter.detectBom(withBom));
        assertArrayEquals("hello".getBytes(StandardCharsets.UTF_8), FileEncodingBomConverter.stripBom(withBom));
    }

    @Test
    void detectsUtf16LeBomAndConvertsToUtf8() {
        byte[] body = "안녕".getBytes(StandardCharsets.UTF_16LE);
        byte[] withBom = new byte[2 + body.length];
        withBom[0] = (byte) 0xFF;
        withBom[1] = (byte) 0xFE;
        System.arraycopy(body, 0, withBom, 2, body.length);

        assertEquals(FileEncodingBomConverter.BomType.UTF_16_LE, FileEncodingBomConverter.detectBom(withBom));
        byte[] utf8 = FileEncodingBomConverter.convert(withBom, StandardCharsets.ISO_8859_1, StandardCharsets.UTF_8, false);
        assertEquals("안녕", new String(utf8, StandardCharsets.UTF_8));
    }

    @Test
    void returnsNoneWhenNoBomPresent() {
        assertEquals(FileEncodingBomConverter.BomType.NONE,
                FileEncodingBomConverter.detectBom("plain".getBytes(StandardCharsets.US_ASCII)));
    }
}
