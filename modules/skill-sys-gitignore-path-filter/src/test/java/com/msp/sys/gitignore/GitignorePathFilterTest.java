package com.msp.sys.gitignore;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GitignorePathFilterTest {

    @Test
    void ignoresWildcardExtensionsAndHonorsNegation() {
        var filter = GitignorePathFilter.parse("""
                # logs
                *.log
                !important.log
                """);
        assertTrue(filter.isIgnored("app.log", false));
        assertTrue(filter.isIgnored("var/logs/err.log", false));
        assertFalse(filter.isIgnored("important.log", false));
    }

    @Test
    void honorsDirectoryOnlySlashRules() {
        var filter = GitignorePathFilter.parse("build/\n");
        assertTrue(filter.isIgnored("build", true));
        assertTrue(filter.isIgnored("sub/build", true));
        assertFalse(filter.isIgnored("build", false));
    }

    @Test
    void supportsDoubleStarRecursivePatterns() {
        var filter = GitignorePathFilter.parse("**/target/**\n");
        assertTrue(filter.isIgnored("target/app.jar", false));
        assertTrue(filter.isIgnored("a/b/target/classes/Main.class", false));
        assertFalse(filter.isIgnored("src/Main.java", false));
    }

    @Test
    void honorsAnchoredRootPaths() {
        var filter = GitignorePathFilter.parse("/.env\n");
        assertTrue(filter.isIgnored(".env", false));
        assertFalse(filter.isIgnored("sub/.env", false));
    }

    @Test
    void normalizesWindowsBackslashes() {
        var filter = GitignorePathFilter.parse("*.tmp\n");
        assertTrue(filter.isIgnored("a\\b\\cache.tmp", false));
    }
}
