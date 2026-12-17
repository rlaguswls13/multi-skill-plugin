package com.msp.sys.shellescape;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShellCommandEscaperTest {

    @Test
    void escapesPosixInjectionCharactersSafely() {
        assertEquals("safe.txt", ShellCommandEscaper.escapeArg("safe.txt", ShellCommandEscaper.ShellDialect.POSIX_SH));
        assertEquals("'hello; rm -rf /'", ShellCommandEscaper.escapeArg("hello; rm -rf /", ShellCommandEscaper.ShellDialect.POSIX_SH));
        assertEquals("'it'\"'\"'s'", ShellCommandEscaper.escapeArg("it's", ShellCommandEscaper.ShellDialect.POSIX_SH));
    }

    @Test
    void escapesPowerShellAndWindowsCmdArgs() {
        assertEquals("'a''b $env:PATH'", ShellCommandEscaper.escapeArg("a'b $env:PATH", ShellCommandEscaper.ShellDialect.POWERSHELL));
        assertEquals("\"echo %%PATH%%\"", ShellCommandEscaper.escapeArg("echo %PATH%", ShellCommandEscaper.ShellDialect.WINDOWS_CMD));
        assertEquals("grep 'foo bar' file.log",
                ShellCommandEscaper.joinCommand(List.of("grep", "foo bar", "file.log"), ShellCommandEscaper.ShellDialect.POSIX_SH));
    }

    @Test
    void rejectsNulByteInArgument() {
        assertThrows(IllegalArgumentException.class,
                () -> ShellCommandEscaper.escapeArg("a\0b", ShellCommandEscaper.ShellDialect.POSIX_SH));
    }
}
