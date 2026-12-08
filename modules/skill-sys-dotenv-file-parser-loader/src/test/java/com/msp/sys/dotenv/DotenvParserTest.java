package com.msp.sys.dotenv;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DotenvParserTest {

    @Test
    void parsesCommentsExportPrefixInlineCommentsBomAndCrlf() {
        String env = "\uFEFF# App config\r\n"
                + "export APP_NAME=multi-skill-plugin  # inline comment\r\n"
                + "APP_PORT=8080\r\n"
                + "COLOR=#ff00aa\r\n"
                + "EMPTY_VAL=\r\n";

        DotenvDocument doc = DotenvParser.parse(env);

        assertEquals("multi-skill-plugin", doc.get("APP_NAME"));
        assertEquals(8080, doc.getInt("APP_PORT", 3000));
        assertEquals("#ff00aa", doc.get("COLOR"));
        assertEquals("", doc.get("EMPTY_VAL"));
        assertEquals(4, doc.size());
    }

    @Test
    void singleQuotedValuesAreLiteralAndSupportMultiline() {
        String env = """
                SECRET='p@ss#word\\n${NOT_EXPANDED}'
                CERT='-----BEGIN CERT-----
                LINE_ONE
                -----END CERT-----'
                """;

        DotenvDocument doc = DotenvParser.parse(env);

        assertEquals("p@ss#word\\n${NOT_EXPANDED}", doc.get("SECRET"));
        assertEquals("-----BEGIN CERT-----\nLINE_ONE\n-----END CERT-----", doc.get("CERT"));
    }

    @Test
    void doubleQuotedValuesSupportEscapesMultilineAndEscapedDollar() {
        String env = """
                GREETING="Hello\\n\\t\\"World\\"\\\\"
                ESCAPED="Literal \\${HOME} here"
                MULTI="line1
                line2"
                """;

        DotenvDocument doc = DotenvParser.parse(env, Map.of("HOME", "/root"));

        assertEquals("Hello\n\t\"World\"\\", doc.get("GREETING"));
        assertEquals("Literal ${HOME} here", doc.get("ESCAPED"));
        assertEquals("line1\nline2", doc.get("MULTI"));
    }

    @Test
    void variableInterpolationWithDefaultsAndBaseEnvironment() {
        String env = """
                HOST=db.internal
                PORT=5432
                EMPTY_VAR=
                JDBC_URL="jdbc:postgresql://${HOST}:${PORT}/${DB_NAME:-appdb}"
                FALLBACK_EMPTY=${EMPTY_VAR:-used_on_empty}
                KEEP_EMPTY=${EMPTY_VAR-only_when_unset}
                FROM_BASE=${EXTERNAL_ENV}/v1
                UNSET_PLAIN=${DOES_NOT_EXIST}
                """;

        DotenvDocument doc = DotenvParser.parse(env, Map.of("EXTERNAL_ENV", "https://api.example.com"));

        assertEquals("jdbc:postgresql://db.internal:5432/appdb", doc.get("JDBC_URL"));
        assertEquals("used_on_empty", doc.get("FALLBACK_EMPTY"));
        assertEquals("", doc.get("KEEP_EMPTY"));
        assertEquals("https://api.example.com/v1", doc.get("FROM_BASE"));
        assertEquals("", doc.get("UNSET_PLAIN"));
    }

    @Test
    void parseFileFromDisk(@TempDir Path tempDir) throws IOException {
        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, "DEBUG=true\nWORKERS=4\n", StandardCharsets.UTF_8);

        DotenvDocument doc = DotenvParser.parseFile(envFile);

        assertTrue(doc.getBoolean("DEBUG", false));
        assertEquals(4, doc.getInt("WORKERS", 1));
        assertFalse(doc.containsKey("MISSING"));
        assertEquals("fallback", doc.getOrDefault("MISSING", "fallback"));
    }

    @Test
    void typedBooleanAndOptionalAccessors() {
        DotenvDocument doc = DotenvParser.parse("A=yes\nB=0\nC=notabool\n");

        assertTrue(doc.getBoolean("A", false));
        assertFalse(doc.getBoolean("B", true));
        assertTrue(doc.find("A").isPresent());
        assertTrue(doc.find("MISSING").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> doc.getBoolean("C", false));
    }

    @Test
    void malformedLinesThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> DotenvParser.parse("MISSING_EQUALS_LINE"));
        assertThrows(IllegalArgumentException.class, () -> DotenvParser.parse("123BADKEY=val"));
        assertThrows(IllegalArgumentException.class, () -> DotenvParser.parse("A=\"unterminated"));
        assertThrows(IllegalArgumentException.class, () -> DotenvParser.parse("A='unterminated"));
        assertThrows(IllegalArgumentException.class, () -> DotenvParser.parse("A=\"ok\" trailing_garbage"));
    }
}
