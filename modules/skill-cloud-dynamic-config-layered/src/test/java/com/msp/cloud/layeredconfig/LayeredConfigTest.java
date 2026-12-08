package com.msp.cloud.layeredconfig;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LayeredConfigTest {

    @Test
    void layerPriorityAndProvenanceTracking() {
        LayeredConfig config = LayeredConfig.builder()
                .putDefaults(Map.of("server.port", "8080", "log.level", "INFO", "db.pool", "10"))
                .putFile(Map.of("server.port", "9090", "log.level", "WARN"))
                .putEnv(Map.of("server.port", "7070"))
                .putOverrides(Map.of("log.level", "DEBUG"))
                .build();

        assertEquals(7070, config.getInt("server.port"));
        assertEquals(ConfigLayer.ENV, config.getSourceLayer("server.port").orElseThrow());

        assertEquals("DEBUG", config.getString("log.level"));
        assertEquals(ConfigLayer.OVERRIDE, config.getSourceLayer("log.level").orElseThrow());

        assertEquals(10, config.getInt("db.pool"));
        assertEquals(ConfigLayer.DEFAULT, config.getSourceLayer("db.pool").orElseThrow());

        List<ConfigValue> provenance = config.getProvenance("server.port");
        assertEquals(3, provenance.size());
        assertEquals(ConfigLayer.ENV, provenance.get(0).sourceLayer());
        assertEquals(ConfigLayer.FILE, provenance.get(1).sourceLayer());
        assertEquals(ConfigLayer.DEFAULT, provenance.get(2).sourceLayer());
    }

    @Test
    void typedGettersSupportStringIntLongDoubleBooleanAndDuration() {
        LayeredConfig config = LayeredConfig.builder()
                .putFileProperties("""
                        app.name=billing-api
                        http.port=8443
                        cache.maxEntries=10000000000
                        sampling.rate=0.25
                        feature.tls=yes
                        feature.legacy=off
                        http.timeout=30s
                        retry.backoff=250ms
                        session.ttl=PT2H
                        """)
                .build();

        assertEquals("billing-api", config.getString("app.name"));
        assertEquals(8443, config.getInt("http.port"));
        assertEquals(10_000_000_000L, config.getLong("cache.maxEntries"));
        assertEquals(0.25, config.getDouble("sampling.rate"), 1e-9);
        assertTrue(config.getBoolean("feature.tls"));
        assertFalse(config.getBoolean("feature.legacy"));
        assertEquals(Duration.ofSeconds(30), config.getDuration("http.timeout"));
        assertEquals(Duration.ofMillis(250), config.getDuration("retry.backoff"));
        assertEquals(Duration.ofHours(2), config.getDuration("session.ttl"));
        assertEquals("fallback", config.getString("missing.key", "fallback"));
        assertEquals(Duration.ofMinutes(5), config.getDuration("missing.dur", Duration.ofMinutes(5)));
    }

    @Test
    void envPrefixNormalizationOverridesFileLayer() {
        LayeredConfig config = LayeredConfig.builder()
                .putFile(Map.of("db.host", "localhost", "db.port", "5432"))
                .putEnvWithPrefix(Map.of(
                        "APP_DB_HOST", "prod-db.internal",
                        "APP_DB_PORT", "6432",
                        "OTHER_VAR", "ignored"
                ), "APP_")
                .build();

        assertEquals("prod-db.internal", config.getString("db.host"));
        assertEquals(6432, config.getInt("db.port"));
        assertEquals(ConfigLayer.ENV, config.getSourceLayer("db.host").orElseThrow());
        assertFalse(config.containsKey("other.var"));
    }

    @Test
    void failFastValidateRequiredListsAllMissingKeys() {
        LayeredConfig config = LayeredConfig.builder()
                .putDefaults(Map.of("db.url", "jdbc:postgresql://localhost/app", "api.token", "   "))
                .build();

        MissingConfigException ex = assertThrows(MissingConfigException.class,
                () -> config.validateRequired("db.url", "api.token", "jwt.secret"));
        assertEquals(Set.of("api.token", "jwt.secret"), ex.missingKeys());
    }

    @Test
    void invalidTypeConversionThrowsConfigConversionExceptionWithProvenance() {
        LayeredConfig config = LayeredConfig.builder()
                .putEnv(Map.of("http.port", "not-a-number", "http.timeout", "10weeks", "flag.x", "maybe"))
                .build();

        ConfigConversionException intEx = assertThrows(ConfigConversionException.class, () -> config.getInt("http.port"));
        assertEquals(ConfigLayer.ENV, intEx.sourceLayer());
        assertEquals("int", intEx.targetType());

        assertThrows(ConfigConversionException.class, () -> config.getDuration("http.timeout"));
        assertThrows(ConfigConversionException.class, () -> config.getBoolean("flag.x"));
        assertThrows(MissingConfigException.class, () -> config.getString("nonexistent"));
    }
}
