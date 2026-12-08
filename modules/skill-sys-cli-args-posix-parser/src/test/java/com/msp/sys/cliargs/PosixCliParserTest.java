package com.msp.sys.cliargs;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PosixCliParserTest {

    @Test
    void schemaFreeParsingOfLongOptionsFlagsBundledShortsAndPositionals() {
        CliParseResult res = PosixCliParser.parse(
                "--host=127.0.0.1", "--verbose", "-abc", "-p=9090", "input.txt", "output.txt");

        assertEquals(Optional.of("127.0.0.1"), res.option("host"));
        assertEquals(Optional.of("9090"), res.option("p"));
        assertTrue(res.hasFlag("verbose"));
        assertTrue(res.hasFlag("a"));
        assertTrue(res.hasFlag("b"));
        assertTrue(res.hasFlag("c"));
        assertFalse(res.hasFlag("z"));
        assertEquals(List.of("input.txt", "output.txt"), res.positionals());
    }

    @Test
    void doubleDashTerminatesOptionParsing() {
        CliParseResult res = PosixCliParser.parse(
                "--dry-run", "--", "--not-a-flag", "-abc", "file.txt");

        assertTrue(res.hasFlag("dry-run"));
        assertFalse(res.hasFlag("not-a-flag"));
        assertFalse(res.hasFlag("a"));
        assertEquals(List.of("--not-a-flag", "-abc", "file.txt"), res.positionals());
    }

    @Test
    void subcommandAndSchemaAwareOptionsAndAliases() {
        PosixCliParser parser = PosixCliParser.builder()
                .subcommands("build", "deploy", "rollback")
                .flag("verbose", 'v', "Enable verbose logging")
                .flag("force", 'f', "Force overwrite")
                .option("env", 'e', "staging", "Target environment")
                .option("output", 'o', null, "Output artifact path")
                .allowUnknownOptions(false)
                .build();

        CliParseResult res = parser.parseArgs(
                "deploy", "-vf", "--env=prod", "-o", "dist/app.jar", "service-api");

        assertEquals(Optional.of("deploy"), res.subcommand());
        assertTrue(res.hasFlag("verbose"));
        assertTrue(res.hasFlag("v"));
        assertTrue(res.hasFlag("force"));
        assertTrue(res.hasFlag("f"));
        assertEquals(Optional.of("prod"), res.option("env"));
        assertEquals(Optional.of("prod"), res.option("e"));
        assertEquals(Optional.of("dist/app.jar"), res.option("output"));
        assertEquals(List.of("service-api"), res.positionals());
    }

    @Test
    void attachedShortOptionValueAndRepeatableOptions() {
        PosixCliParser parser = PosixCliParser.builder()
                .flag("verbose", 'v', "Verbose")
                .option("define", 'D', null, "Key-value pair")
                .build();

        CliParseResult res = parser.parseArgs("-vDmode=fast", "-D", "threads=8", "--define=cache=on");

        assertTrue(res.hasFlag("verbose"));
        assertEquals(List.of("mode=fast", "threads=8", "cache=on"), res.optionValues("define"));
        assertEquals(Optional.of("cache=on"), res.option("D"));
    }

    @Test
    void appliesDefaultsWhenOptionsOmitted() {
        PosixCliParser parser = PosixCliParser.builder()
                .option("port", 'p', "8080", "Server port")
                .option("host", 'h', "localhost", "Bind host")
                .build();

        CliParseResult res = parser.parseArgs("--port", "9000");

        assertEquals("9000", res.optionOrDefault("port", "0"));
        assertEquals("localhost", res.optionOrDefault("host", "0.0.0.0"));
        assertEquals("fallback", res.optionOrDefault("missing", "fallback"));
    }

    @Test
    void standaloneDashIsTreatedAsPositional() {
        CliParseResult res = PosixCliParser.parse("-v", "-", "out.log");

        assertTrue(res.hasFlag("v"));
        assertEquals(List.of("-", "out.log"), res.positionals());
    }

    @Test
    void strictModeRejectsUnknownOptionsMissingValuesAndFlagValues() {
        PosixCliParser parser = PosixCliParser.builder()
                .flag("quiet", 'q', "Quiet mode")
                .option("output", 'o', null, "Output file")
                .allowUnknownOptions(false)
                .build();

        assertThrows(IllegalArgumentException.class, () -> parser.parseArgs("--unknown"));
        assertThrows(IllegalArgumentException.class, () -> parser.parseArgs("-z"));
        assertThrows(IllegalArgumentException.class, () -> parser.parseArgs("--output"));
        assertThrows(IllegalArgumentException.class, () -> parser.parseArgs("-o"));
        assertThrows(IllegalArgumentException.class, () -> parser.parseArgs("--quiet=true"));
        assertThrows(IllegalArgumentException.class, () -> parser.parseArgs("-q=true"));
    }
}
