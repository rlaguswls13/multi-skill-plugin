package com.msp.starter.dsltpl;

import com.msp.dsl.convcommit.ConventionalCommit;
import com.msp.dsl.convcommit.SemVerBump;
import com.msp.dsl.handlebars.HandlebarsEngine;
import com.msp.dsl.jinja.JinjaEngine;
import com.msp.dsl.mermaid.ArrowType;
import com.msp.dsl.mermaid.EdgeStyle;
import com.msp.dsl.mermaid.NodeShape;
import com.msp.dsl.mjml.MjmlCompileResult;
import com.msp.dsl.peg.Peg;
import com.msp.dsl.peg.PegParser;
import com.msp.dsl.sqltpl.BoundSql;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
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

    // ==================== Batch 2 Integration Tests ====================

    @Test
    void convertsInfixToRpnAndEvaluatesWithVariablesAndFunctions() {
        List<String> rpn = DslTemplateKit.toRpn("sqrt(abs(x)) + 2 ^ 3 ^ 2");
        assertEquals(List.of("x", "abs", "sqrt", "2", "3", "2", "^", "^", "+"), rpn);
        assertEquals(516.0, DslTemplateKit.evalRpn("sqrt(abs(x)) + 2 ^ 3 ^ 2", Map.of("x", -16)), 1e-9);
    }

    @Test
    void evaluatesCelLiteAccessPolicyExpression() {
        Map<String, Object> ctx = Map.of(
                "request", Map.of(
                        "path", "/api/v2/admin/users",
                        "user", Map.of("role", "admin", "scopes", List.of("read", "write"))
                )
        );
        boolean allowed = DslTemplateKit.evalCelBoolean(
                "request.user.role == \"admin\" && \"write\" in request.user.scopes && request.path.startsWith('/api/v2/')",
                ctx
        );
        assertTrue(allowed);
        assertEquals("HIGH", DslTemplateKit.evalCel("size(request.user.scopes) >= 2 ? 'HIGH' : 'LOW'", ctx));
    }

    @Test
    void navigatesNestedObjectGraphSafelyWithFallback() {
        record Owner(String name) {}
        Map<String, Object> graph = Map.of(
                "clusters", List.of(Map.of("owner", new Owner("platform-team")))
        );

        assertEquals("platform-team", DslTemplateKit.navigateProperty(graph, "clusters[0].owner.name"));
        assertEquals("unassigned", DslTemplateKit.navigatePropertyOrDefault(graph, "clusters[0].backup?.owner?.name", "unassigned"));
    }

    @Test
    void queriesNestedJsonWithJmesPathFilterSortAndMultiSelect() {
        Map<String, Object> payload = Map.of(
                "items", List.of(
                        Map.of("name", "b", "price", 30),
                        Map.of("name", "a", "price", 15),
                        Map.of("name", "c", "price", 5)
                )
        );

        Object sortedNames = DslTemplateKit.searchJmesPath(
                "items[?price > 10] | sort_by(@, &price) | [*].name",
                payload
        );
        assertEquals(List.of("a", "b"), sortedNames);
    }

    @Test
    void filtersAndTransformsNestedDataWithJqLitePipeEngine() {
        Map<String, Object> payload = Map.of(
                "items", List.of(
                        Map.of("name", "svc-a", "active", true, "replicas", 2),
                        Map.of("name", "svc-b", "active", false, "replicas", 1),
                        Map.of("name", "svc-c", "active", true, "replicas", 4)
                )
        );

        List<Object> activeNames = DslTemplateKit.evalJq(".items[] | select(.active == true) | .name", payload);
        assertEquals(List.of("svc-a", "svc-c"), activeNames);
        assertEquals(List.of(4L, 2L, 8L), DslTemplateKit.evalJqSingle(".items | map(.replicas * 2)", payload));
    }

    // ==================== Batch 3 Integration Tests (11..15) ====================

    @Test
    void rendersHandlebarsTemplateWithCustomHelperAndEachLoop() {
        HandlebarsEngine hbs = DslTemplateKit.newHandlebarsEngine()
                .registerHelper("shout", (args, opts) -> String.valueOf(args.get(0)).toUpperCase(Locale.ROOT) + "!");

        String rendered = hbs.render(
                "{{shout user.name}} {{#each items}}[{{@index}}:{{this}}]{{/each}}",
                Map.of("user", Map.of("name", "alice"), "items", List.of("x", "y"))
        );
        assertEquals("ALICE! [0:x][1:y]", rendered);
    }

    @Test
    void rendersJinjaControlTemplateWithFiltersIfAndForLoop() {
        JinjaEngine jinja = DslTemplateKit.newJinjaEngine()
                .registerFilter("wrap", (v, args) -> "[" + v + "]");

        String tpl = "{% set title = name | trim | upper %}{{ title | wrap }}: {% for t in tags %}{{ t }}{% if not loop.last %}, {% endif %}{% endfor %}";
        String rendered = jinja.render(tpl, Map.of("name", "  release  ", "tags", List.of("v2", "lts")));
        assertEquals("[RELEASE]: v2, lts", rendered);
    }

    @Test
    void compilesMjmlEmailTemplateIntoResponsiveHtml() {
        String mjml = """
                <mjml>
                  <mj-head><mj-title>Order Confirmed</mj-title></mj-head>
                  <mj-body background-color="#f8fafc">
                    <mj-section>
                      <mj-column>
                        <mj-text font-size="16px">Thank you for your order!</mj-text>
                        <mj-button href="https://example.com/orders/1">View Order</mj-button>
                      </mj-column>
                    </mj-section>
                  </mj-body>
                </mjml>
                """;

        MjmlCompileResult res = DslTemplateKit.compileMjml(mjml);
        assertTrue(res.warnings().isEmpty());
        assertTrue(res.html().contains("<title>Order Confirmed</title>"));
        assertTrue(res.html().contains("href=\"https://example.com/orders/1\""));
    }

    @Test
    void bindsDynamicSqlTemplateWithWhereIfAndForeachSafely() {
        String sqlTpl = """
                SELECT id, title FROM articles
                <where>
                  <if test="author != null">AND author = #{author}</if>
                  <if test="tags != null">
                    AND tag IN <foreach collection="tags" item="t" open="(" separator=", " close=")">#{t}</foreach>
                  </if>
                </where>
                """;

        BoundSql bound = DslTemplateKit.bindSql(sqlTpl, Map.of(
                "author", "kim",
                "tags", List.of("java", "dsl")
        ));
        assertEquals("SELECT id, title FROM articles WHERE author = ? AND tag IN (?, ?)", bound.sql());
        assertEquals(List.of("kim", "java", "dsl"), bound.parameters());
    }

    @Test
    void parsesKeyValuePairsUsingPackratPegCombinators() {
        PegParser<String> key = DslTemplateKit.pegRegex("[a-z]+");
        PegParser<String> val = DslTemplateKit.pegRegex("[0-9]+");
        PegParser<List<Object>> kv = Peg.sequence(key, DslTemplateKit.pegLiteral("="), val);

        List<Object> parsed = kv.parseFull("port=8080").valueOrThrow();
        assertEquals(List.of("port", "=", "8080"), parsed);
    }

    @Test
    void batch4DslSkillsViaFacade() {
        assertTrue(DslTemplateKit.compileNfaRegex("(ab|cd)+").matches("abcd"));

        var lexer = DslTemplateKit.newLexer(List.of(
                new com.msp.dsl.lexer.RuleBasedLexerScanner.TokenRule("ID", "[a-z]+", false)));
        assertEquals(1, lexer.tokenize("hello").size());

        assertTrue(DslTemplateKit.validateEbnf("s = \"a\" ;").valid());
        assertTrue(DslTemplateKit.parseBooleanQuery("java AND NOT legacy").matches("Java 21", Map.of()));
        assertEquals("0 9 * * *", DslTemplateKit.cronDsl().minute("0").hour("9").build());
    }

    @Test
    void batch5DslSkillsViaFacade() {
        assertEquals(15.0, DslTemplateKit.evalExcelFormula("=SUM(A1, 5)", Map.of("A1", 10.0)), 1e-9);

        var sheet = DslTemplateKit.newCellRecalculator();
        sheet.setConstant("A1", 4);
        sheet.setFormula("B1", java.util.Set.of("A1"), m -> m.get("A1") * 3);
        assertEquals(12.0, sheet.valueOf("B1"), 1e-9);

        var sb = DslTemplateKit.newPriceSandbox(java.util.Set.of("p"), 10, 2);
        assertEquals(new java.math.BigDecimal("20.00"), sb.evaluate("p * 2", Map.of("p", java.math.BigDecimal.TEN)));

        assertEquals("1 item", DslTemplateKit.formatIcuMessage("{n, plural, one {# item} other {# items}}", Map.of("n", 1)));
        assertEquals("Hi Kim", DslTemplateKit.formatNamedPrintf("Hi %(u)s", Map.of("u", "Kim")));
    }

    @Test
    void batch6DslSkillsViaFacade() {
        assertEquals("a {\n  b;\n}", DslTemplateKit.prettyPrintCode("a{b;}", 2));
        assertArrayEquals(new int[]{0, 1, -1}, DslTemplateKit.decodeSourceMapVlq(DslTemplateKit.encodeSourceMapVlq(0, 1, -1)));
        assertTrue(DslTemplateKit.highlightJavaHtml("return 1;").contains("hl-keyword"));
        assertTrue(DslTemplateKit.generateJavaRecord("p", "Item", List.of(
                new com.msp.dsl.recordgen.JavaRecordCodeGenerator.FieldSpec("String", "id", true))).contains("public record Item"));
        assertTrue(DslTemplateKit.generateOpenApiClientStub("p", "Api", List.of(
                new com.msp.dsl.clientstub.OpenApiClientStubGenerator.EndpointSpec("ping", "GET", "/ping", null, "String"))).contains("String ping();"));
    }

    @Test
    void batch7DslSkillsViaFacade() {
        assertTrue(DslTemplateKit.graphqlQuery("Q").field("ping", f -> {}).build().contains("query Q"));
        assertTrue(DslTemplateKit.newPlantUmlBuilder().addType(
                com.msp.dsl.plantuml.PlantUmlClassBuilder.TypeKind.CLASS, "A", null).build().contains("class A"));
        assertTrue(DslTemplateKit.newMarkdownBuilder().heading(1, "Doc").build().startsWith("# Doc"));
        assertEquals("<div>&lt;x&gt;</div>", DslTemplateKit.htmlElement("div").text("<x>").render());
        assertEquals("<a id=\"1\"/>", DslTemplateKit.xmlElement("a").attr("id", "1").render());
    }

    @Test
    void batch8DslAndLinterSkillsViaFacade() {
        assertTrue(DslTemplateKit.newCssBuilder().rule(".box", r -> r.grid("1fr 1fr", "8px")).build().contains("display: grid;"));
        assertTrue(DslTemplateKit.lintDockerfile("FROM eclipse-temurin:21-jre\nUSER 1000\n").issues().isEmpty());
        assertFalse(DslTemplateKit.lintGitHubActions("jobs:\n  b:\n    steps:\n      - uses: actions/checkout@v4\n").isEmpty());
        assertEquals(1, DslTemplateKit.parseNginxConf("server { listen 80; }").findByName("server").size());
        assertTrue(DslTemplateKit.lintCrontab("@daily /opt/run.sh\n").isValid());
    }

    @Test
    void batch9DslConfigParsersViaFacade() {
        assertEquals("127.0.0.1", DslTemplateKit.parseHostsFile("127.0.0.1 local").resolveIp("local").orElseThrow());
        assertEquals("ops", DslTemplateKit.parseSshConfig("Host prod-*\n  User ops\n").resolve("prod-1").get("user"));
        assertEquals("1.0.0", DslTemplateKit.parseChangelog("## [1.0.0] - 2026-01-01\n### Added\n- init\n").get(0).version());
        assertEquals(1, DslTemplateKit.analyzeGitDiffStat("diff --git a/x b/x\n+line\n").totalAdditions());
        assertTrue(DslTemplateKit.parseMakefile(".PHONY: test\ntest:\n\techo ok\n").targets().get("test").phony());
    }

    @Test
    void batch10DslSkillsViaFacade() {
        assertEquals("com.msp", DslTemplateKit.parseMavenCoords("com.msp:a:1.0").group());
        assertEquals(1, DslTemplateKit.readPomDependencies(
                "<project><dependencies><dependency><groupId>g</groupId><artifactId>a</artifactId><version>1</version></dependency></dependencies></project>").size());
        assertEquals("b", DslTemplateKit.parseAndInterpolateIni("[s]\na=b\nc=${a}\n").get("s").get("c"));
        assertEquals(List.of("x"), DslTemplateKit.extractTemplateVariables("hi {{x}}"));
        assertTrue(DslTemplateKit.checkSafeExpression("x + 1", java.util.Set.of("x")).safe());
    }
}
