package com.msp.dsl.convcommit;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ConventionalCommitParserTest {

    @Test
    void parsesSimpleFeatAndFixCommits() {
        ConventionalCommit feat = ConventionalCommitParser.parse("feat: add dark mode toggle");
        assertEquals("feat", feat.type());
        assertEquals(Optional.empty(), feat.scope());
        assertFalse(feat.breaking());
        assertEquals("add dark mode toggle", feat.description());
        assertEquals(SemVerBump.MINOR, ConventionalCommitParser.determineBump(feat));

        ConventionalCommit fix = ConventionalCommitParser.parse("fix(auth): handle expired refresh token");
        assertEquals("fix", fix.type());
        assertEquals(Optional.of("auth"), fix.scope());
        assertFalse(fix.breaking());
        assertEquals(SemVerBump.PATCH, ConventionalCommitParser.determineBump(fix));
    }

    @Test
    void parsesBreakingChangeBangIndicator() {
        ConventionalCommit commit = ConventionalCommitParser.parse("feat(api)!: remove legacy v1 endpoints");
        assertEquals("feat", commit.type());
        assertEquals(Optional.of("api"), commit.scope());
        assertTrue(commit.breaking());
        assertEquals(SemVerBump.MAJOR, ConventionalCommitParser.determineBump(commit));
    }

    @Test
    void parsesBodyFootersAndBreakingChangeFooter() {
        String raw = """
                refactor(core): migrate configuration loader to YAML

                Replaces the old XML-based configuration loader with a streamlined YAML parser.

                Reviewed-by: Alice
                Refs #412
                BREAKING CHANGE: config.xml is no longer supported
                """;
        ConventionalCommit commit = ConventionalCommitParser.parse(raw);
        assertEquals("refactor", commit.type());
        assertEquals(Optional.of("core"), commit.scope());
        assertTrue(commit.breaking());
        assertEquals("Replaces the old XML-based configuration loader with a streamlined YAML parser.", commit.body().orElseThrow());
        assertEquals(3, commit.footers().size());
        assertEquals(new CommitFooter("Reviewed-by", "Alice"), commit.footers().get(0));
        assertEquals(new CommitFooter("Refs", "412"), commit.footers().get(1));
        assertEquals(Optional.of("config.xml is no longer supported"), commit.breakingChangeNote());
        assertEquals(SemVerBump.MAJOR, ConventionalCommitParser.determineBump(commit));
    }

    @Test
    void calculatesNextSemVerAcrossCommitHistory() {
        List<ConventionalCommit> patchBatch = List.of(
                ConventionalCommitParser.parse("docs: update README"),
                ConventionalCommitParser.parse("fix: correct null check")
        );
        assertEquals("1.2.4", ConventionalCommitParser.calculateNextVersion("1.2.3", patchBatch));

        List<ConventionalCommit> minorBatch = List.of(
                ConventionalCommitParser.parse("fix: typo"),
                ConventionalCommitParser.parse("feat(ui): add export button")
        );
        assertEquals("1.3.0", ConventionalCommitParser.calculateNextVersion("v1.2.3", minorBatch));

        List<ConventionalCommit> majorBatch = List.of(
                ConventionalCommitParser.parse("feat: minor addition"),
                ConventionalCommitParser.parse("chore!: drop Java 17 support")
        );
        assertEquals("2.0.0", ConventionalCommitParser.calculateNextVersion("1.2.3", majorBatch));
    }

    @Test
    void nonReleaseCommitTypesYieldNoneBump() {
        List<ConventionalCommit> chores = List.of(
                ConventionalCommitParser.parse("chore(deps): bump junit"),
                ConventionalCommitParser.parse("docs: add architecture diagram"),
                ConventionalCommitParser.parse("test: add unit tests")
        );
        assertEquals(SemVerBump.NONE, ConventionalCommitParser.determineBump(chores));
        assertEquals("2.1.0", ConventionalCommitParser.calculateNextVersion("2.1.0", chores));
    }

    @Test
    void rejectsInvalidCommitHeadersAndInvalidSemVer() {
        assertThrows(IllegalArgumentException.class, () -> ConventionalCommitParser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> ConventionalCommitParser.parse("just a random message"));
        assertThrows(IllegalArgumentException.class, () -> ConventionalCommitParser.parse("feat:no space after colon"));
        assertEquals(Optional.empty(), ConventionalCommitParser.tryParse("WIP commit"));
        assertThrows(IllegalArgumentException.class, () -> SemVer.parse("1.2"));
        assertThrows(IllegalArgumentException.class, () -> SemVer.parse("invalid"));
    }
}
