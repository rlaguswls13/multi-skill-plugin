package com.msp.sys.envsecret;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class EnvSecretFileResolverTest {

    @Test
    void prefersMountedSecretFileOverDirectEnvVar(@TempDir Path dir) throws IOException {
        Path secretFile = dir.resolve("db_pass");
        Files.writeString(secretFile, "super-secret-value\n");
        var resolver = new EnvSecretFileResolver(Map.of(
                "DB_PASS", "fallback",
                "DB_PASS_FILE", secretFile.toString()));
        assertEquals("super-secret-value", resolver.resolveRequired("DB_PASS"));
    }

    @Test
    void fallsBackToDirectEnvVarWhenFileKeyAbsent() throws IOException {
        var resolver = new EnvSecretFileResolver(Map.of("API_KEY", "direct-token"));
        assertEquals(Optional.of("direct-token"), resolver.resolve("API_KEY"));
    }

    @Test
    void failsFastWhenReferencedSecretFileMissing() {
        var resolver = new EnvSecretFileResolver(Map.of("TOKEN_FILE", "/nonexistent/path/secret.txt"));
        assertThrows(NoSuchFileException.class, () -> resolver.resolve("TOKEN"));
    }
}
