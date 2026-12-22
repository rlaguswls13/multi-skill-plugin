package com.msp.sys.clitree;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CliTreeVisualizerTest {

    @Test
    void rendersUnicodeBoxDrawingTree() {
        var root = new CliTreeVisualizer.TreeNode("root", List.of(
                new CliTreeVisualizer.TreeNode("src", List.of(CliTreeVisualizer.TreeNode.leaf("Main.java"))),
                CliTreeVisualizer.TreeNode.leaf("build.gradle")));
        String out = CliTreeVisualizer.render(root, CliTreeVisualizer.Style.UNICODE);
        assertEquals("root\n├── src\n│   └── Main.java\n└── build.gradle\n", out);
    }

    @Test
    void rendersAsciiTreeForLegacyTerminals() {
        var root = new CliTreeVisualizer.TreeNode("app", List.of(
                CliTreeVisualizer.TreeNode.leaf("a"),
                CliTreeVisualizer.TreeNode.leaf("b")));
        String out = CliTreeVisualizer.render(root, CliTreeVisualizer.Style.ASCII);
        assertEquals("app\n|-- a\n\\-- b\n", out);
    }

    @Test
    void rejectsNullRoot() {
        assertThrows(NullPointerException.class,
                () -> CliTreeVisualizer.render(null, CliTreeVisualizer.Style.ASCII));
    }
}
