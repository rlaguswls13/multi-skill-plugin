package com.msp.dsl.changelog;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SemverChangelogParserTest {

    private static final String MD = """
            # Changelog
            ## [2.0.0] - 2026-12-20
            ### Added
            - New streaming parser
            - Zero-dep crypto module
            ### Fixed
            - Memory leak in cache

            ## [1.0.0] - 2026-01-01
            ### Added
            - Initial release
            """;

    @Test
    void parsesAllReleasesAndCategories() {
        var releases = SemverChangelogParser.parse(MD);
        assertEquals(2, releases.size());
        assertEquals("2.0.0", releases.get(0).version());
        assertEquals("2026-12-20", releases.get(0).date());
        assertEquals(List.of("New streaming parser", "Zero-dep crypto module"),
                releases.get(0).changesByCategory().get("Added"));
    }

    @Test
    void findsSpecificReleaseVersion() {
        var r = SemverChangelogParser.findVersion(MD, "1.0.0").orElseThrow();
        assertEquals(List.of("Initial release"), r.changesByCategory().get("Added"));
    }

    @Test
    void returnsEmptyForUnknownVersion() {
        assertTrue(SemverChangelogParser.findVersion(MD, "9.9.9").isEmpty());
    }
}
