package com.msp.dsl.makefile;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MakefileTargetParserTest {

    private static final String MAKEFILE =
            ".PHONY: clean test\n"
            + "build: clean compile\n"
            + "\techo building\n"
            + "clean:\n"
            + "\trm -rf build\n";

    @Test
    void parsesTargetsPrerequisitesAndRecipes() {
        var parsed = MakefileTargetParser.parse(MAKEFILE);
        var build = parsed.targets().get("build");
        assertNotNull(build);
        assertEquals(List.of("clean", "compile"), build.prerequisites());
        assertEquals(List.of("echo building"), build.recipes());
        assertFalse(build.phony());
    }

    @Test
    void identifiesPhonyTargets() {
        var parsed = MakefileTargetParser.parse(MAKEFILE);
        assertEquals(Set.of("clean", "test"), parsed.phonyTargets());
        assertTrue(parsed.targets().get("clean").phony());
    }

    @Test
    void ignoresVariableAssignments() {
        var parsed = MakefileTargetParser.parse("CC := gcc\nall:\n\t$(CC) main.c\n");
        assertEquals(1, parsed.targets().size());
        assertTrue(parsed.targets().containsKey("all"));
    }
}
