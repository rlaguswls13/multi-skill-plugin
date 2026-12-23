package com.msp.dsl.crontablint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrontabFileParserLinterTest {

    @Test
    void parsesEnvVarsMacrosAndStandardEntries() {
        String crontab = """
                # System jobs
                SHELL=/bin/bash
                PATH="/usr/local/bin:/usr/bin:/bin"
                @daily /opt/backup.sh
                */15 9-17 * * 1-5 /opt/sync.sh --quiet
                """;
        var res = CrontabFileParserLinter.parseAndLint(crontab);
        assertTrue(res.isValid());
        assertEquals("/bin/bash", res.envVars().get("SHELL"));
        assertEquals("/usr/local/bin:/usr/bin:/bin", res.envVars().get("PATH"));
        assertEquals(2, res.entries().size());
        assertEquals("@daily", res.entries().get(0).schedule());
    }

    @Test
    void reportsOutOfRangeFieldAndUnknownMacro() {
        String crontab = """
                65 * * * * /bin/bad-min
                @quarterly /bin/bad-macro
                """;
        var res = CrontabFileParserLinter.parseAndLint(crontab);
        assertFalse(res.isValid());
        assertEquals(2, res.errors().size());
    }

    @Test
    void reportsTruncatedLineMissingCommand() {
        var res = CrontabFileParserLinter.parseAndLint("0 12 * * *");
        assertFalse(res.isValid());
        assertEquals(1, res.errors().size());
    }
}
