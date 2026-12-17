package com.msp.obs.flamegraph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FlamegraphFoldedExporterTest {

    @Test
    void aggregatesAndExportsFoldedStacks() {
        var exp = new FlamegraphFoldedExporter();
        exp.recordStack(List.of("main", "parse", "tokenize"), 3);
        exp.recordStack(List.of("main", "parse", "tokenize"), 2);
        exp.recordStack(List.of("main", "render"), 4);

        String out = exp.exportFoldedText();
        assertEquals("main;parse;tokenize 5\nmain;render 4\n", out);
        assertEquals(9L, exp.totalWeight());
    }

    @Test
    void convertsTopDownJavaStackTraceToRootToLeaf() {
        var exp = new FlamegraphFoldedExporter();
        StackTraceElement[] trace = {
                new StackTraceElement("com.app.Db", "query", "Db.java", 10),
                new StackTraceElement("com.app.Main", "run", "Main.java", 5)
        };
        exp.recordThreadStackTrace(trace, 1);
        assertEquals("com.app.Main.run;com.app.Db.query 1\n", exp.exportFoldedText());
    }

    @Test
    void validatesEmptyFramesAndWeight() {
        var exp = new FlamegraphFoldedExporter();
        assertThrows(IllegalArgumentException.class, () -> exp.recordStack(List.of(), 1));
        assertThrows(IllegalArgumentException.class, () -> exp.recordStack(List.of("a"), 0));
    }
}
