package com.msp.sys.ttyprompt;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StdinTtyPromptHelperTest {

    @Test
    void handlesTextDefaultConfirmAndNumberedChoice() throws Exception {
        String input = "\ny\n2\n";
        StringWriter sw = new StringWriter();
        var helper = new StdinTtyPromptHelper(new BufferedReader(new StringReader(input)), new PrintWriter(sw));

        assertEquals("localhost", helper.promptText("Host", "localhost"));
        assertTrue(helper.promptConfirm("Continue", false));
        assertEquals("staging", helper.promptChoice("Env", List.of("dev", "staging", "prod")));
        assertTrue(sw.toString().contains("2) staging"));
    }

    @Test
    void masksSecretCharactersCompletely() {
        assertEquals("******", StdinTtyPromptHelper.maskSecret("s3cr3t", '*'));
        assertEquals("", StdinTtyPromptHelper.maskSecret("", '*'));
    }

    @Test
    void rejectsEmptyOptionsOrOutOfRangeSelection() {
        var helper = new StdinTtyPromptHelper(new BufferedReader(new StringReader("9\n")), new PrintWriter(new StringWriter()));
        assertThrows(IllegalArgumentException.class, () -> helper.promptChoice("Pick", List.of()));
        assertThrows(IllegalArgumentException.class, () -> helper.promptChoice("Pick", List.of("a", "b")));
    }
}
