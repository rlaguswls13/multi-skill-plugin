package com.msp.msg.wfyaml;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkflowDslYamlLoaderTest {

    @Test
    void parsesWorkflowAndComputesTopologicalOrder() {
        String yaml = """
                name: deploy
                steps:
                  - id: notify
                    action: slack.send
                    needs: [build]
                  - id: build
                    action: gradle.build
                    needs: []
                """;
        var wf = WorkflowDslYamlLoader.parse(yaml);
        assertEquals("deploy", wf.name());
        assertEquals(List.of("build", "notify"), wf.executionOrder());
    }

    @Test
    void detectsCycles() {
        String yaml = """
                name: bad
                steps:
                  - id: a
                    action: x
                    needs: [b]
                  - id: b
                    action: y
                    needs: [a]
                """;
        assertThrows(IllegalArgumentException.class, () -> WorkflowDslYamlLoader.parse(yaml).executionOrder());
    }

    @Test
    void detectsMissingDependency() {
        String yaml = "name: miss\nsteps:\n  - id: a\n    action: x\n    needs: [ghost]\n";
        assertThrows(IllegalArgumentException.class, () -> WorkflowDslYamlLoader.parse(yaml).executionOrder());
    }
}
