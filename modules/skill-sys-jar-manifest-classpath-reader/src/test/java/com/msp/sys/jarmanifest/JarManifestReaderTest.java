package com.msp.sys.jarmanifest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.*;

class JarManifestReaderTest {

    @Test
    void readsManifestFromJarFile(@TempDir Path dir) throws Exception {
        Path jar = dir.resolve("app.jar");
        Manifest mf = new Manifest();
        mf.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        mf.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "com.example.Main");
        mf.getMainAttributes().put(Attributes.Name.IMPLEMENTATION_VERSION, "3.0.0");
        mf.getMainAttributes().put(Attributes.Name.CLASS_PATH, "lib/a.jar lib/b.jar");
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jar), mf)) {
            jos.flush();
        }

        var info = JarManifestReader.readFromJar(jar);
        assertEquals("com.example.Main", info.mainClass());
        assertEquals("3.0.0", info.implementationVersion());
        assertEquals(List.of("lib/a.jar", "lib/b.jar"), info.classPathEntries());
    }

    @Test
    void readsManifestFromString() throws Exception {
        String text = "Manifest-Version: 1.0\r\nImplementation-Title: MSP\r\n\r\n";
        var info = JarManifestReader.readFromString(text);
        assertEquals("MSP", info.implementationTitle());
        assertTrue(info.classPathEntries().isEmpty());
    }

    @Test
    void handlesCustomAttributes() throws Exception {
        var info = JarManifestReader.readFromString("Manifest-Version: 1.0\r\nX-Build-Sha: abc123\r\n\r\n");
        assertEquals("abc123", info.allAttributes().get("X-Build-Sha"));
    }
}
