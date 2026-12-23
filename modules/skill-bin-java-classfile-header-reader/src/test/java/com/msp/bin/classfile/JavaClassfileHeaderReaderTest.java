package com.msp.bin.classfile;

import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaClassfileHeaderReaderTest {

    @Test
    void readsOwnCompiledClassfileMetadata() throws Exception {
        String res = "/" + JavaClassfileHeaderReader.class.getName().replace('.', '/') + ".class";
        byte[] bytes;
        try (InputStream is = JavaClassfileHeaderReader.class.getResourceAsStream(res)) {
            bytes = is.readAllBytes();
        }
        var info = JavaClassfileHeaderReader.read(bytes);
        assertEquals(65, info.majorVersion()); // Java 21
        assertEquals(21, info.javaRelease());
        assertEquals(JavaClassfileHeaderReader.class.getName(), info.className());
        assertTrue(info.constantPoolCount() > 10);
    }

    @Test
    void rejectsInvalidMagicHeader() {
        assertThrows(IllegalArgumentException.class,
                () -> JavaClassfileHeaderReader.read(new byte[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9}));
    }

    @Test
    void rejectsTruncatedInput() {
        assertThrows(IllegalArgumentException.class, () -> JavaClassfileHeaderReader.read(new byte[]{1, 2}));
    }
}
