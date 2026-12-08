package com.msp.starter.dsltpl;

import com.msp.dsl.convcommit.ConventionalCommit;
import com.msp.dsl.convcommit.SemVerBump;
import com.msp.dsl.mermaid.ArrowType;
import com.msp.dsl.mermaid.EdgeStyle;
import com.msp.dsl.mermaid.NodeShape;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DslTemplateKitTest {

    @Test
    void evaluatesDynamicPricingFormulaViaPrattExpressionParser() {
        Map<String, Object> vars = Map.of("unitPrice", 25000, "qty", 3, "coupon", 5000, "vip", true);
        double total = DslTemplateKit.evalDouble("max(0, unitPrice * qty - coupon)", vars);
        boolean freeShipping = DslTemplateKit.evalBoolean("vip || (unitPrice * qty >= 100000)", vars);

        assertEquals(70000.0, total, 1e-9);
        assertTrue(freeShipping);
    }

    @Test
    void rendersHtmlEscapedAndSectionedMustacheTemplate() {
        String tpl = """
                <h1>{{title}}</h1>
                <ul>{{#items}}<li>{{name}}</li>{{/items}}</ul>{{^items}}<p>Empty</p>{{/items}}""";
        String rendered = DslTemplateKit.renderTemplate(tpl, Map.of(
                "title", "Release <v2.0>",
                "items", List.of(Map.of("name", "Pratt"), Map.of("name", "Mustache"))
        ));

        assertTrue(rendered.contains("<h1>Release &lt;v2.0&gt;</h1>"));
        assertTrue(rendered.contains("<li>Pratt</li><li>Mustache</li>"));
        assertFalse(rendered.contains("<p>Empty</p>"));
    }

    @Test
    void evaluatesJsonLogicBusinessRuleAst() {
        Map<String, Object> rule = Map.of(
                "if", List.of(
                        Map.of("and", List.of(
                                Map.of(">=", List.of(Map.of("var", "age"), 20)),
                                Map.of("in", List.of(Map.of("var", "country"), List.of("KR", "JP", "US")))
                        )),
                        "APPROVED",
                        "REVIEW"
                )
        );

        assertEquals("APPROVED", DslTemplateKit.evaluateRule(rule, Map.of("age", 28, "country", "KR")));
        assertEquals("REVIEW", DslTemplateKit.evaluateRule(rule, Map.of("age", 17, "country", "KR")));
    }

    @Test
    void parsesConventionalCommitsAndComputesNextSemVer() {
        List<ConventionalCommit> commits = List.of(
                DslTemplateKit.parseCommit("fix(parser): guard against empty input"),
                DslTemplateKit.parseCommit("feat(dsl): add custom function registry"),
                DslTemplateKit.parseCommit("docs: add usage examples")
        );

        assertEquals(SemVerBump.MINOR, DslTemplateKit.determineBump(commits));
        assertEquals("2.1.0", DslTemplateKit.calculateNextVersion("2.0.3", commits));
    }

    @Test
    void buildsFlowchartAndSequenceDiagramMarkdown() {
        String flow = DslTemplateKit.flowchartLr()
                .node("req", "HTTP Request (JSON)", NodeShape.STADIUM)
                .node("rule", "JsonLogic Engine", NodeShape.DIAMOND)
                .edge("req", "rule", "Evaluate", EdgeStyle.SOLID)
                .buildMarkdown();

        String seq = DslTemplateKit.sequenceDiagram()
                .participant("ci", "CI Pipeline")
                .participant("rel", "Release Bot")
                .message("ci", "rel", "Analyze commits", ArrowType.SOLID_ARROW)
                .noteRightOf("rel", "Compute SemVer bump")
                .buildMarkdown();

        assertTrue(flow.startsWith("```mermaid\nflowchart LR\n"));
        assertTrue(flow.contains("rule{\"JsonLogic Engine\"}"));
        assertTrue(seq.startsWith("```mermaid\nsequenceDiagram\n"));
        assertTrue(seq.contains("ci->>rel: Analyze commits"));
    }

    @Test
    void endToEndCiReleaseNotePipelineCombiningCommitsTemplateAndDiagram() {
        List<ConventionalCommit> commits = List.of(
                DslTemplateKit.parseCommit("feat(api)!: switch token format to Ed25519"),
                DslTemplateKit.parseCommit("fix(cache): avoid stale read")
        );
        String nextVersion = DslTemplateKit.calculateNextVersion("1.4.2", commits);
        assertEquals("2.0.0", nextVersion);

        List<Map<String, Object>> commitRows = commits.stream()
                .map(c -> Map.<String, Object>of(
                        "type", c.type(),
                        "description", c.description(),
                        "breaking", c.breaking()
                ))
                .toList();

        String diagram = DslTemplateKit.flowchartTd()
                .node("vOld", "v1.4.2")
                .node("vNew", "v" + nextVersion)
                .edge("vOld", "vNew", "MAJOR")
                .buildMarkdown();

        String releaseNotes = DslTemplateKit.renderTemplate(
                "## Release v{{version}}\n{{#commits}}- [{{type}}] {{description}}{{#breaking}} (BREAKING){{/breaking}}\n{{/commits}}\n{{{diagram}}}",
                Map.of("version", nextVersion, "commits", commitRows, "diagram", diagram)
        );

        assertTrue(releaseNotes.contains("## Release v2.0.0"));
        assertTrue(releaseNotes.contains("- [feat] switch token format to Ed25519 (BREAKING)"));
        assertTrue(releaseNotes.contains("```mermaid\nflowchart TD"));
    }
}
