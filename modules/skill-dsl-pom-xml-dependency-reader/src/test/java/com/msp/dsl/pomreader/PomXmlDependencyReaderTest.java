package com.msp.dsl.pomreader;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PomXmlDependencyReaderTest {

    @Test
    void extractsDependenciesAndDefaultsScopeToCompile() {
        String pom = """
                <project>
                  <dependencies>
                    <dependency>
                      <groupId>com.msp</groupId>
                      <artifactId>skill-a</artifactId>
                      <version>2.0.0</version>
                    </dependency>
                    <dependency>
                      <groupId>org.junit.jupiter</groupId>
                      <artifactId>junit-jupiter</artifactId>
                      <version>5.10.2</version>
                      <scope>test</scope>
                    </dependency>
                  </dependencies>
                </project>
                """;
        var deps = PomXmlDependencyReader.readDependencies(pom);
        assertEquals(2, deps.size());
        assertEquals("compile", deps.get(0).scope());
        assertEquals("test", deps.get(1).scope());
    }

    @Test
    void returnsEmptyWhenNoDependencies() {
        assertTrue(PomXmlDependencyReader.readDependencies("<project/>").isEmpty());
    }

    @Test
    void blocksXxeDoctype() {
        assertThrows(IllegalArgumentException.class,
                () -> PomXmlDependencyReader.readDependencies("<!DOCTYPE p><project/>"));
    }
}
