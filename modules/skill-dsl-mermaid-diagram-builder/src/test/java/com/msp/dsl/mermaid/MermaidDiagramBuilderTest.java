package com.msp.dsl.mermaid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MermaidDiagramBuilderTest {

    @Test
    void buildsFlowchartTdWithMultipleNodeShapesAndEdges() {
        String diagram = MermaidDiagramBuilder.flowchartTd()
                .node("start", "Start Request", NodeShape.STADIUM)
                .node("check", "Is Authenticated?", NodeShape.DIAMOND)
                .node("db", "PostgreSQL (Primary)", NodeShape.CYLINDER)
                .edge("start", "check")
                .edge("check", "db", "Yes")
                .build();

        assertTrue(diagram.startsWith("flowchart TD\n"));
        assertTrue(diagram.contains("start([\"Start Request\"])"));
        assertTrue(diagram.contains("check{\"Is Authenticated?\"}"));
        assertTrue(diagram.contains("db[(\"PostgreSQL (Primary)\")]"));
        assertTrue(diagram.contains("start --> check"));
        assertTrue(diagram.contains("check -->|\"Yes\"| db"));
    }

    @Test
    void quotesSpecialCharactersAndNewlinesSafelyInFlowchartLabels() {
        String diagram = MermaidDiagramBuilder.flowchartLr()
                .node("api", "API \"v2\" (REST)\nJSON Payload")
                .edge("api", "out", "Status [200] | \"OK\"", EdgeStyle.DOTTED)
                .build();

        assertTrue(diagram.contains("api[\"API #quot;v2#quot; (REST)<br/>JSON Payload\"]"));
        assertTrue(diagram.contains("api -.->|\"Status [200] | #quot;OK#quot;\"| out"));
    }

    @Test
    void buildsFlowchartWithSubgraphsAndMarkdownFence() {
        String markdown = MermaidDiagramBuilder.flowchartTd()
                .subgraph("cluster_app", "Application Layer (Java 21)", sub -> sub
                        .node("gw", "API Gateway", NodeShape.ROUNDED)
                        .node("svc", "Rule Service")
                        .edge("gw", "svc", "gRPC", EdgeStyle.THICK))
                .buildMarkdown();

        assertTrue(markdown.startsWith("```mermaid\nflowchart TD\n"));
        assertTrue(markdown.contains("    subgraph cluster_app[\"Application Layer (Java 21)\"]\n"));
        assertTrue(markdown.contains("        gw(\"API Gateway\")\n"));
        assertTrue(markdown.contains("        gw ==>|\"gRPC\"| svc\n"));
        assertTrue(markdown.contains("    end\n```"));
    }

    @Test
    void buildsSequenceDiagramWithParticipantsActorsMessagesAndNotes() {
        String diagram = MermaidDiagramBuilder.sequenceDiagram()
                .actor("user", "End User")
                .participant("api", "Order API")
                .participant("db", "Order DB")
                .message("user", "api", "POST /orders")
                .activate("api")
                .noteRightOf("api", "Evaluate JsonLogic rules")
                .message("api", "db", "INSERT order", ArrowType.SOLID_ARROW)
                .message("db", "api", "201 Created", ArrowType.DOTTED_ARROW)
                .deactivate("api")
                .noteOver("user", "api", "Order confirmed")
                .build();

        assertTrue(diagram.startsWith("sequenceDiagram\n"));
        assertTrue(diagram.contains("    actor user as End User"));
        assertTrue(diagram.contains("    participant api as Order API"));
        assertTrue(diagram.contains("    user->>api: POST /orders"));
        assertTrue(diagram.contains("    activate api"));
        assertTrue(diagram.contains("    Note right of api: Evaluate JsonLogic rules"));
        assertTrue(diagram.contains("    db-->>api: 201 Created"));
        assertTrue(diagram.contains("    deactivate api"));
        assertTrue(diagram.contains("    Note over user,api: Order confirmed"));
    }

    @Test
    void rejectsInvalidNodeAndParticipantIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> MermaidDiagramBuilder.flowchartTd().node("", "Label"));
        assertThrows(IllegalArgumentException.class, () -> MermaidDiagramBuilder.flowchartTd().node("123bad", "Label"));
        assertThrows(IllegalArgumentException.class, () -> MermaidDiagramBuilder.flowchartTd().edge("good", "bad id"));
        assertThrows(IllegalArgumentException.class, () -> MermaidDiagramBuilder.sequenceDiagram().participant("bad;id"));
    }
}
