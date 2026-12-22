package com.msp.test.fixtureloader;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FixtureTemplateLoaderTest {

    @Test
    void interpolatesPlaceholdersInJsonAndYamlTemplates() {
        String tpl = "{\"user\":\"{{user}}\",\"port\":{{port}}}";
        String out = FixtureTemplateLoader.interpolate(tpl, Map.of("user", "alice", "port", 8080), true);
        assertEquals("{\"user\":\"alice\",\"port\":8080}", out);
    }

    @Test
    void strictModeRejectsMissingVariableWhileLenientPreservesPlaceholder() {
        assertThrows(IllegalArgumentException.class,
                () -> FixtureTemplateLoader.interpolate("hello {{missing}}", Map.of(), true));
        assertEquals("hello {{missing}}",
                FixtureTemplateLoader.interpolate("hello {{missing}}", Map.of(), false));
    }

    @Test
    void throwsOnMissingClasspathFixture() {
        assertThrows(IllegalArgumentException.class,
                () -> FixtureTemplateLoader.loadResource(getClass().getClassLoader(), "nonexistent/fixture.json", Map.of(), true));
    }
}
