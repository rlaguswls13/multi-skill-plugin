package com.msp.sys.jvmflags;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JvmFlagArgsInspectorTest {

    @Test
    void parsesMemoryPropertiesAndXxFlags() {
        var parsed = JvmFlagArgsInspector.parse(List.of(
                "-Xms512m", "-Xmx2g", "-Dapp.env=prod",
                "-XX:+UseG1GC", "-XX:-UseCompressedOops", "-XX:MaxGCPauseMillis=100", "--enable-preview"
        ));
        assertEquals("512m", parsed.xms());
        assertEquals("2g", parsed.xmx());
        assertEquals("prod", parsed.systemProperties().get("app.env"));
        assertEquals(Optional.of(true), parsed.isXxEnabled("UseG1GC"));
        assertEquals(Optional.of(false), parsed.isXxEnabled("UseCompressedOops"));
        assertEquals("100", parsed.valuedXxFlags().get("MaxGCPauseMillis"));
        assertEquals(List.of("--enable-preview"), parsed.otherArgs());
    }

    @Test
    void inspectsCurrentJvmWithoutError() {
        var current = JvmFlagArgsInspector.inspectCurrentJvm();
        assertNotNull(current.systemProperties());
    }

    @Test
    void handlesEmptyOrNullArgs() {
        var parsed = JvmFlagArgsInspector.parse(null);
        assertTrue(parsed.systemProperties().isEmpty());
        assertNull(parsed.xmx());
    }
}
