package com.msp.dsl.mavencoord;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GradleMavenCoordsParserTest {

    @Test
    void parsesFullCoordinateWithClassifierAndExtension() {
        var c = GradleMavenCoordsParser.parse("com.msp:skill-core:2.0.0:sources@zip");
        assertEquals("com.msp", c.group());
        assertEquals("skill-core", c.artifact());
        assertEquals("2.0.0", c.version());
        assertEquals("sources", c.classifier());
        assertEquals("zip", c.extension());
        assertEquals("com/msp/skill-core/2.0.0/skill-core-2.0.0-sources.zip", c.toRepositoryPath());
    }

    @Test
    void defaultsExtensionToJar() {
        var c = GradleMavenCoordsParser.parse("org.example:lib:1.2.3");
        assertEquals("jar", c.extension());
        assertEquals("org.example:lib:1.2.3", c.toGav());
    }

    @Test
    void rejectsMalformedCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> GradleMavenCoordsParser.parse("only-one-part"));
        assertThrows(IllegalArgumentException.class, () -> GradleMavenCoordsParser.parse("a:b:c:d:e"));
    }
}
