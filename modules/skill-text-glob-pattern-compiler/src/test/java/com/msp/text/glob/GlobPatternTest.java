package com.msp.text.glob;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GlobPatternTest {

    @Test
    void matchesWildcardsAndGlobstarDirectories() {
        GlobPattern javaFiles = GlobPattern.compile("src/**/*.java");
        assertTrue(javaFiles.matches("src/Main.java"));
        assertTrue(javaFiles.matches("src/com/msp/App.java"));
        assertTrue(javaFiles.matches("src\\com\\msp\\App.java"));
        assertFalse(javaFiles.matches("test/com/msp/App.java"));
        assertFalse(javaFiles.matches("src/com/msp/App.kt"));

        GlobPattern buildOutputs = GlobPattern.compile("build/**");
        assertTrue(buildOutputs.matches("build/libs/app.jar"));
        assertTrue(buildOutputs.matches("build/a.txt"));
        assertFalse(buildOutputs.matches("build"));
    }

    @Test
    void matchesQuestionMarkAndCharacterClasses() {
        GlobPattern logPattern = GlobPattern.compile("logs/app-[0-9][0-9]?.log");
        assertTrue(logPattern.matches("logs/app-01a.log"));
        assertTrue(logPattern.matches("logs/app-99Z.log"));
        assertFalse(logPattern.matches("logs/app-a1a.log"));
        assertFalse(logPattern.matches("logs/app-01.log"));

        GlobPattern negated = GlobPattern.compile("file_[!0-9].txt");
        assertTrue(negated.matches("file_a.txt"));
        assertFalse(negated.matches("file_5.txt"));
    }

    @Test
    void expandsSimpleAndNestedBraces() {
        GlobPattern multiExt = GlobPattern.compile("src/**/*.{java,kt,{yml,yaml}}");
        assertEquals(4, multiExt.expandedPatterns().size());

        List<String> paths = List.of(
                "src/App.java",
                "src/core/Engine.kt",
                "src/resources/application.yml",
                "src/resources/config.yaml",
                "src/README.md"
        );
        List<String> filtered = multiExt.filter(paths);
        assertEquals(4, filtered.size());
        assertFalse(filtered.contains("src/README.md"));
    }

    @Test
    void avoidsCatastrophicBacktrackingOnAdversarialInput() {
        GlobPattern adversarial = GlobPattern.compile("*a*a*a*a*a*a*a*a*a*a*a*a*b");
        String longNonMatching = "a".repeat(300);

        assertTimeoutPreemptively(Duration.ofMillis(200), () -> {
            assertFalse(adversarial.matches(longNonMatching));
            assertTrue(adversarial.matches(longNonMatching + "b"));
        });
    }

    @Test
    void supportsEscapedMetacharacters() {
        GlobPattern literalStar = GlobPattern.compile("docs/note\\*.txt");
        assertTrue(literalStar.matches("docs/note*.txt"));
        assertFalse(literalStar.matches("docs/note123.txt"));
    }

    @Test
    void rejectsInvalidGlobPatterns() {
        assertThrows(IllegalArgumentException.class, () -> GlobPattern.compile(null));
        assertThrows(IllegalArgumentException.class, () -> GlobPattern.compile(""));
        assertThrows(IllegalArgumentException.class, () -> GlobPattern.compile("src/{a,b"));
        assertThrows(IllegalArgumentException.class, () -> GlobPattern.compile("src/a,b}"));
        assertThrows(IllegalArgumentException.class, () -> GlobPattern.compile("file_[a-z.txt"));
        assertThrows(IllegalArgumentException.class, () -> GlobPattern.compile("file_[z-a].txt"));
    }
}
