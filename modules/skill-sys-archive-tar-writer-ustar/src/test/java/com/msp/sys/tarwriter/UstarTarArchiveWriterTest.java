package com.msp.sys.tarwriter;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UstarTarArchiveWriterTest {

    @Test
    void writesAndReadsValidUstarArchive() throws IOException {
        byte[] tar = UstarTarArchiveWriter.writeArchive(List.of(
                new UstarTarArchiveWriter.TarEntry("hello.txt", "world".getBytes(StandardCharsets.UTF_8), 0644),
                new UstarTarArchiveWriter.TarEntry("dir/data.bin", new byte[]{1, 2, 3, 4}, 0600)
        ));
        assertEquals(0, tar.length % 512);
        var entries = UstarTarArchiveWriter.readArchive(tar);
        assertEquals(2, entries.size());
        assertEquals("hello.txt", entries.get(0).name());
        assertEquals("world", new String(entries.get(0).content(), StandardCharsets.UTF_8));
        assertEquals(0644, entries.get(0).mode());
    }

    @Test
    void detectsCorruptedHeaderChecksum() throws IOException {
        byte[] tar = UstarTarArchiveWriter.writeArchive(List.of(
                new UstarTarArchiveWriter.TarEntry("a.txt", new byte[]{1}, 0644)));
        tar[0] = 'z';
        assertThrows(IllegalArgumentException.class, () -> UstarTarArchiveWriter.readArchive(tar));
    }

    @Test
    void rejectsNonMultipleOf512Bytes() {
        assertThrows(IllegalArgumentException.class, () -> UstarTarArchiveWriter.readArchive(new byte[100]));
    }
}
