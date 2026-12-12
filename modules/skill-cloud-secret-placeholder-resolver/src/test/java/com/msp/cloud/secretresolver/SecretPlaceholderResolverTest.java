package com.msp.cloud.secretresolver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecretPlaceholderResolverTest {

    @Test
    void resolvesEnvMapAndFileSources(@TempDir Path tempDir) throws Exception {
        Path secretFile = tempDir.resolve("db_password.txt");
        Files.writeString(secretFile, "s3cr3t-pass\n");

        SecretPlaceholderResolver resolver = SecretPlaceholderResolver.builder()
                .env(Map.of("DB_HOST", "pg-prod.internal", "DB_USER", "app_svc"))
                .map(Map.of("db.port", "5432", "db.name", "orders"))
                .build();

        String jdbc = resolver.resolve(
                "jdbc:postgresql://${env:DB_HOST}:${map:db.port}/${map:db.name}?user=${env:DB_USER}&password=${file:"
                        + secretFile.toAbsolutePath() + "}");

        assertEquals(
                "jdbc:postgresql://pg-prod.internal:5432/orders?user=app_svc&password=s3cr3t-pass",
                jdbc);
    }

    @Test
    void supportsDefaultsAndNestedPlaceholderFallbacks(@TempDir Path tempDir) {
        SecretPlaceholderResolver resolver = SecretPlaceholderResolver.builder()
                .env(Map.of("REGION", "ap-northeast-2"))
                .map(Map.of("fallback.host", "localhost"))
                .baseDir(tempDir)
                .build();

        assertEquals("8080", resolver.resolve("${env:MISSING_PORT:-8080}"));
        assertEquals("localhost", resolver.resolve("${env:PRIMARY_HOST:-${map:fallback.host}}"));
        assertEquals("default-token", resolver.resolve("${file:missing-token.txt:-default-token}"));
        assertEquals("ap-northeast-2", resolver.resolve("${env:REGION:-us-east-1}"));
    }

    @Test
    void resolvesChainedMultiHopReferences() {
        SecretPlaceholderResolver resolver = SecretPlaceholderResolver.builder()
                .env(Map.of("FINAL_KEY", "api-key-999"))
                .map(Map.of(
                        "level1", "${map:level2}",
                        "level2", "Bearer ${env:FINAL_KEY}"
                ))
                .build();

        assertEquals("Bearer api-key-999", resolver.resolve("${map:level1}"));
    }

    @Test
    void detectsDirectAndIndirectCircularReferences() {
        SecretPlaceholderResolver direct = SecretPlaceholderResolver.builder()
                .map(Map.of("self", "${map:self}"))
                .build();
        SecretResolutionException ex1 = assertThrows(
                SecretResolutionException.class, () -> direct.resolve("${map:self}"));
        assertTrue(ex1.getMessage().contains("Circular"));

        SecretPlaceholderResolver indirect = SecretPlaceholderResolver.builder()
                .map(Map.of(
                        "a", "${map:b}",
                        "b", "${map:c}",
                        "c", "${map:a}"
                ))
                .build();
        SecretResolutionException ex2 = assertThrows(
                SecretResolutionException.class, () -> indirect.resolve("${map:a}"));
        assertTrue(ex2.getMessage().contains("Circular"));
    }

    @Test
    void strictVsLenientModeOnMissingKeysAndFiles(@TempDir Path tempDir) {
        SecretPlaceholderResolver strict = SecretPlaceholderResolver.builder()
                .env(Map.of())
                .baseDir(tempDir)
                .mode(ResolutionMode.STRICT)
                .build();

        assertThrows(SecretResolutionException.class, () -> strict.resolve("${env:NO_SUCH_KEY}"));
        assertThrows(SecretResolutionException.class, () -> strict.resolve("${file:missing.secret}"));

        SecretPlaceholderResolver lenient = SecretPlaceholderResolver.builder()
                .env(Map.of("PRESENT", "ok"))
                .baseDir(tempDir)
                .mode(ResolutionMode.LENIENT)
                .build();

        assertEquals("ok-${env:MISSING}-${file:missing.secret}",
                lenient.resolve("${env:PRESENT}-${env:MISSING}-${file:missing.secret}"));
    }

    @Test
    void resolveAllAndMalformedPlaceholderRejection(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("jwt.key"), "hmac-secret-256");

        SecretPlaceholderResolver resolver = SecretPlaceholderResolver.builder()
                .env(Map.of("APP_ENV", "prod"))
                .baseDir(tempDir)
                .build();

        Map<String, String> resolved = resolver.resolveAll(Map.of(
                "env", "${env:APP_ENV}",
                "jwt.secret", "${file:jwt.key}",
                "plain", "static-value"
        ));

        assertEquals("prod", resolved.get("env"));
        assertEquals("hmac-secret-256", resolved.get("jwt.secret"));
        assertEquals("static-value", resolved.get("plain"));

        assertThrows(SecretResolutionException.class, () -> resolver.resolve("${unknown:key}"));
        assertThrows(SecretResolutionException.class, () -> resolver.resolve("${env:unclosed"));
        assertThrows(SecretResolutionException.class, () -> resolver.resolve("${noScheme}"));
    }
}
