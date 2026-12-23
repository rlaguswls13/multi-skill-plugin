package com.msp.starter.dsltpl;

import com.msp.dsl.cel.CelEvaluator;
import com.msp.dsl.cel.CelExpression;
import com.msp.dsl.convcommit.ConventionalCommit;
import com.msp.dsl.convcommit.ConventionalCommitParser;
import com.msp.dsl.convcommit.SemVerBump;
import com.msp.dsl.handlebars.HandlebarsEngine;
import com.msp.dsl.handlebars.HandlebarsTemplate;
import com.msp.dsl.jinja.JinjaEngine;
import com.msp.dsl.jinja.JinjaTemplate;
import com.msp.dsl.jmespath.JmesPathEngine;
import com.msp.dsl.jmespath.JmesPathExpression;
import com.msp.dsl.jqlite.JqFilter;
import com.msp.dsl.jqlite.JqLiteEngine;
import com.msp.dsl.jsonlogic.JsonLogicEvaluator;
import com.msp.dsl.mermaid.FlowchartBuilder;
import com.msp.dsl.mermaid.FlowchartDirection;
import com.msp.dsl.mermaid.MermaidDiagramBuilder;
import com.msp.dsl.mermaid.SequenceDiagramBuilder;
import com.msp.dsl.mjml.MjmlCompileResult;
import com.msp.dsl.mjml.MjmlCompiler;
import com.msp.dsl.mustache.MustacheEngine;
import com.msp.dsl.mustache.MustacheTemplate;
import com.msp.dsl.peg.Peg;
import com.msp.dsl.peg.PegParser;
import com.msp.dsl.pratt.Expr;
import com.msp.dsl.pratt.PrattExpressionParser;
import com.msp.dsl.propnav.PropertyNavigator;
import com.msp.dsl.propnav.PropertyPath;
import com.msp.dsl.rpn.ShuntingYardEvaluator;
import com.msp.dsl.sqltpl.BoundSql;
import com.msp.dsl.sqltpl.SqlTemplate;
import com.msp.dsl.boolquery.BooleanSearchQueryAst;
import com.msp.dsl.crondsl.CronDslBuilder;
import com.msp.dsl.ebnf.EbnfGrammarValidator;
import com.msp.dsl.lexer.RuleBasedLexerScanner;
import com.msp.dsl.regexnfa.ThompsonRegexEngine;
import com.msp.dsl.sqltpl.SqlTemplateEngine;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Unified Facade Kit for {@code starter-dsl-template} aggregating all 15 pure Java 21
 * Compiler, AST, DSL, Template &amp; Expression Engine modules.
 */
public final class DslTemplateKit {

    private DslTemplateKit() {
    }

    // ==================== 1. Pratt Expression Parser ====================

    public static PrattExpressionParser newExpressionParser() {
        return new PrattExpressionParser();
    }

    public static Expr parseExpression(String expression) {
        return PrattExpressionParser.parseDefault(expression);
    }

    public static Object evalExpression(String expression, Map<String, ?> variables) {
        return PrattExpressionParser.evalDefault(expression, variables);
    }

    public static double evalDouble(String expression, Map<String, ?> variables) {
        return PrattExpressionParser.evalDoubleDefault(expression, variables);
    }

    public static boolean evalBoolean(String expression, Map<String, ?> variables) {
        return PrattExpressionParser.evalBooleanDefault(expression, variables);
    }

    // ==================== 2. Mustache Template Engine ====================

    public static MustacheTemplate compileTemplate(String template) {
        return MustacheEngine.compile(template);
    }

    public static String renderTemplate(String template, Map<String, ?> context) {
        return MustacheEngine.render(template, context);
    }

    // ==================== 3. JsonLogic Rule Evaluator ====================

    public static JsonLogicEvaluator newRuleEvaluator() {
        return new JsonLogicEvaluator();
    }

    public static Object evaluateRule(Object rule, Object data) {
        return JsonLogicEvaluator.applyDefault(rule, data);
    }

    public static boolean evaluateRuleAsBoolean(Object rule, Object data) {
        return JsonLogicEvaluator.applyAsBooleanDefault(rule, data);
    }

    // ==================== 4. Conventional Commit Parser ====================

    public static ConventionalCommit parseCommit(String rawMessage) {
        return ConventionalCommitParser.parse(rawMessage);
    }

    public static Optional<ConventionalCommit> tryParseCommit(String rawMessage) {
        return ConventionalCommitParser.tryParse(rawMessage);
    }

    public static SemVerBump determineBump(ConventionalCommit commit) {
        return ConventionalCommitParser.determineBump(commit);
    }

    public static SemVerBump determineBump(List<ConventionalCommit> commits) {
        return ConventionalCommitParser.determineBump(commits);
    }

    public static String calculateNextVersion(String currentVersion, List<ConventionalCommit> commits) {
        return ConventionalCommitParser.calculateNextVersion(currentVersion, commits);
    }

    // ==================== 5. Mermaid Diagram Builder ====================

    public static FlowchartBuilder flowchart(FlowchartDirection direction) {
        return MermaidDiagramBuilder.flowchart(direction);
    }

    public static FlowchartBuilder flowchartTd() {
        return MermaidDiagramBuilder.flowchartTd();
    }

    public static FlowchartBuilder flowchartLr() {
        return MermaidDiagramBuilder.flowchartLr();
    }

    public static SequenceDiagramBuilder sequenceDiagram() {
        return MermaidDiagramBuilder.sequenceDiagram();
    }

    // ==================== 6. Shunting-Yard RPN Evaluator ====================

    public static ShuntingYardEvaluator newRpnEvaluator() {
        return new ShuntingYardEvaluator();
    }

    public static List<String> toRpn(String infix) {
        return ShuntingYardEvaluator.toRpnDefault(infix);
    }

    public static double evalRpn(String infix) {
        return ShuntingYardEvaluator.evalDefault(infix);
    }

    public static double evalRpn(String infix, Map<String, ? extends Number> variables) {
        return ShuntingYardEvaluator.evalDefault(infix, variables);
    }

    // ==================== 7. CEL-lite Policy Expression Evaluator ====================

    public static CelExpression compileCel(String expression) {
        return CelEvaluator.compile(expression);
    }

    public static Object evalCel(String expression, Map<String, ?> context) {
        return CelEvaluator.eval(expression, context);
    }

    public static boolean evalCelBoolean(String expression, Map<String, ?> context) {
        return CelEvaluator.evalBoolean(expression, context);
    }

    // ==================== 8. SpEL Property Navigator ====================

    public static PropertyPath parsePropertyPath(String path) {
        return PropertyNavigator.parse(path);
    }

    public static Object navigateProperty(Object root, String path) {
        return PropertyNavigator.get(root, path);
    }

    public static Optional<Object> findProperty(Object root, String path) {
        return PropertyNavigator.find(root, path);
    }

    public static <T> T navigatePropertyOrDefault(Object root, String path, T defaultValue) {
        return PropertyNavigator.getOrDefault(root, path, defaultValue);
    }

    // ==================== 9. JMESPath-lite Query Engine ====================

    public static JmesPathExpression compileJmesPath(String query) {
        return JmesPathEngine.compile(query);
    }

    public static Object searchJmesPath(String query, Object data) {
        return JmesPathEngine.search(query, data);
    }

    // ==================== 10. jq-lite Filter Engine ====================

    public static JqFilter compileJq(String filter) {
        return JqLiteEngine.compile(filter);
    }

    public static List<Object> evalJq(String filter, Object input) {
        return JqLiteEngine.eval(filter, input);
    }

    public static Object evalJqSingle(String filter, Object input) {
        return JqLiteEngine.evalSingle(filter, input);
    }

    // ==================== 11. Handlebars Helper Engine ====================

    public static HandlebarsEngine newHandlebarsEngine() {
        return new HandlebarsEngine();
    }

    public static HandlebarsTemplate compileHandlebars(String template) {
        return new HandlebarsEngine().compile(template);
    }

    public static String renderHandlebars(String template, Map<String, ?> context) {
        return HandlebarsEngine.renderDefault(template, context);
    }

    // ==================== 12. Jinja Control Template Engine ====================

    public static JinjaEngine newJinjaEngine() {
        return new JinjaEngine();
    }

    public static JinjaTemplate compileJinja(String template) {
        return new JinjaEngine().compile(template);
    }

    public static String renderJinja(String template, Map<String, ?> context) {
        return JinjaEngine.renderDefault(template, context);
    }

    // ==================== 13. MJML Email Layout Compiler ====================

    public static MjmlCompiler newMjmlCompiler() {
        return new MjmlCompiler();
    }

    public static MjmlCompileResult compileMjml(String mjml) {
        return new MjmlCompiler().compile(mjml);
    }

    public static String compileMjmlToHtml(String mjml) {
        return MjmlCompiler.compileDefault(mjml);
    }

    // ==================== 14. MyBatis-lite Dynamic SQL Template ====================

    public static SqlTemplate compileSqlTemplate(String template) {
        return new SqlTemplateEngine().compile(template);
    }

    public static BoundSql bindSql(String template, Map<String, ?> params) {
        return SqlTemplateEngine.bindDefault(template, params);
    }

    // ==================== 15. Packrat PEG Parser Combinator ====================

    public static PegParser<String> pegLiteral(String text) {
        return Peg.literal(text);
    }

    public static PegParser<String> pegRegex(String pattern) {
        return Peg.regex(pattern);
    }

    public static PegParser<Character> pegCharRange(char min, char max) {
        return Peg.charRange(min, max);
    }

    public static <T> PegParser<T> pegLazy(Supplier<PegParser<T>> supplier) {
        return Peg.lazy(supplier);
    }

    // ==================== 16. Thompson NFA Regex Engine (Batch 4) ====================
    public static ThompsonRegexEngine compileNfaRegex(String pattern) {
        return ThompsonRegexEngine.compile(pattern);
    }

    // ==================== 17. Rule-Based Lexer Scanner ====================
    public static RuleBasedLexerScanner newLexer(List<RuleBasedLexerScanner.TokenRule> rules) {
        return new RuleBasedLexerScanner(rules);
    }

    // ==================== 18. EBNF Grammar Validator ====================
    public static EbnfGrammarValidator.ValidationReport validateEbnf(String ebnfSource) {
        return EbnfGrammarValidator.validate(ebnfSource);
    }

    // ==================== 19. Boolean Search Query AST ====================
    public static BooleanSearchQueryAst.Node parseBooleanQuery(String query) {
        return BooleanSearchQueryAst.parse(query);
    }

    // ==================== 20. Cron-Like DSL Builder ====================
    public static CronDslBuilder cronDsl() {
        return CronDslBuilder.schedule();
    }

    // ==================== 21. Excel Formula Evaluator (Batch 5) ====================
    public static double evalExcelFormula(String formula, Map<String, Double> cells) {
        return com.msp.dsl.excelformula.ExcelFormulaEvaluator.evaluate(formula, cells);
    }

    // ==================== 22. Dependency Cell Recalculator (Batch 5) ====================
    public static com.msp.dsl.cellrecalc.DependencyCellRecalculator newCellRecalculator() {
        return new com.msp.dsl.cellrecalc.DependencyCellRecalculator();
    }

    // ==================== 23. Unit Price Formula Sandbox (Batch 5) ====================
    public static com.msp.dsl.pricesandbox.UnitPriceFormulaSandbox newPriceSandbox(
            java.util.Set<String> allowedVars, int maxOps, int scale) {
        return new com.msp.dsl.pricesandbox.UnitPriceFormulaSandbox(allowedVars, maxOps, scale);
    }

    // ==================== 24. ICU i18n Message Formatter (Batch 5) ====================
    public static String formatIcuMessage(String pattern, Map<String, Object> args) {
        return com.msp.dsl.icuformat.IcuMessageFormatterLite.format(pattern, args);
    }

    // ==================== 25. Named Printf Formatter (Batch 5) ====================
    public static String formatNamedPrintf(String template, Map<String, ?> values) {
        return com.msp.dsl.namedprintf.NamedPrintfFormatter.format(template, values);
    }

    // ==================== 26. Code Pretty Printer (Batch 6) ====================
    public static String prettyPrintCode(String source, int indentSpaces) {
        return com.msp.dsl.prettyprint.CodeFormatterPrettyPrinter.format(source, indentSpaces);
    }

    // ==================== 27. Source Map v3 VLQ Codec (Batch 6) ====================
    public static String encodeSourceMapVlq(int... values) {
        return com.msp.dsl.sourcemap.SourceMapV3VlqCodec.encodeSegment(values);
    }

    public static int[] decodeSourceMapVlq(String encoded) {
        return com.msp.dsl.sourcemap.SourceMapV3VlqCodec.decodeSegment(encoded);
    }

    // ==================== 28. Syntax Highlighter HTML (Batch 6) ====================
    public static String highlightJavaHtml(String code) {
        return com.msp.dsl.highlighter.SyntaxHighlighterHtml.highlightJava(code);
    }

    // ==================== 29. Java Record Code Generator (Batch 6) ====================
    public static String generateJavaRecord(
            String packageName, String recordName,
            List<com.msp.dsl.recordgen.JavaRecordCodeGenerator.FieldSpec> fields) {
        return com.msp.dsl.recordgen.JavaRecordCodeGenerator.generate(packageName, recordName, fields);
    }

    // ==================== 30. OpenAPI Client Stub Generator (Batch 6) ====================
    public static String generateOpenApiClientStub(
            String packageName, String interfaceName,
            List<com.msp.dsl.clientstub.OpenApiClientStubGenerator.EndpointSpec> endpoints) {
        return com.msp.dsl.clientstub.OpenApiClientStubGenerator.generateClientInterface(packageName, interfaceName, endpoints);
    }

    // ==================== 31. GraphQL Query Builder DSL (Batch 7) ====================
    public static com.msp.dsl.gqlbuilder.GraphQlQueryBuilderDsl graphqlQuery(String operationName) {
        return com.msp.dsl.gqlbuilder.GraphQlQueryBuilderDsl.query(operationName);
    }

    // ==================== 32. PlantUML Class Builder (Batch 7) ====================
    public static com.msp.dsl.plantuml.PlantUmlClassBuilder newPlantUmlBuilder() {
        return new com.msp.dsl.plantuml.PlantUmlClassBuilder();
    }

    // ==================== 33. Markdown Document Builder (Batch 7) ====================
    public static com.msp.dsl.mdbuilder.MarkdownDocumentBuilder newMarkdownBuilder() {
        return new com.msp.dsl.mdbuilder.MarkdownDocumentBuilder();
    }

    // ==================== 34. HTML Tag DSL Builder (Batch 7) ====================
    public static com.msp.dsl.htmldsl.HtmlTagDslBuilder htmlElement(String tag) {
        return com.msp.dsl.htmldsl.HtmlTagDslBuilder.el(tag);
    }

    // ==================== 35. XML Fluent Stream Builder (Batch 7) ====================
    public static com.msp.dsl.xmldsl.XmlFluentStreamBuilder xmlElement(String name) {
        return com.msp.dsl.xmldsl.XmlFluentStreamBuilder.element(name);
    }

    // ==================== 36. CSS Grid/Flex Style Builder (Batch 8) ====================
    public static com.msp.dsl.cssbuilder.CssStyleSheetBuilder newCssBuilder() {
        return new com.msp.dsl.cssbuilder.CssStyleSheetBuilder();
    }

    // ==================== 37. Dockerfile AST Linter (Batch 8) ====================
    public static com.msp.dsl.dockerlint.DockerfileAstLinter.LintReport lintDockerfile(String dockerfile) {
        return com.msp.dsl.dockerlint.DockerfileAstLinter.lint(dockerfile);
    }

    // ==================== 38. GitHub Actions YAML Linter (Batch 8) ====================
    public static List<com.msp.dsl.ghalint.GitHubActionsYamlLinter.Finding> lintGitHubActions(String workflowYaml) {
        return com.msp.dsl.ghalint.GitHubActionsYamlLinter.lint(workflowYaml);
    }

    // ==================== 39. Nginx Conf Block Parser (Batch 8) ====================
    public static com.msp.dsl.nginxconf.NginxConfBlockParser.Directive parseNginxConf(String configText) {
        return com.msp.dsl.nginxconf.NginxConfBlockParser.parse(configText);
    }

    // ==================== 40. Crontab File Parser & Linter (Batch 8) ====================
    public static com.msp.dsl.crontablint.CrontabFileParserLinter.ParseResult lintCrontab(String crontabText) {
        return com.msp.dsl.crontablint.CrontabFileParserLinter.parseAndLint(crontabText);
    }

    // ==================== 41–45. Batch 9 Expansion ====================
    public static com.msp.dsl.hostsfile.HostsFileParserEditor parseHostsFile(String content) {
        return com.msp.dsl.hostsfile.HostsFileParserEditor.parse(content);
    }

    public static com.msp.dsl.sshconfig.SshConfigHostResolver parseSshConfig(String sshConfig) {
        return com.msp.dsl.sshconfig.SshConfigHostResolver.parse(sshConfig);
    }

    public static List<com.msp.dsl.changelog.SemverChangelogParser.ReleaseSection> parseChangelog(String markdown) {
        return com.msp.dsl.changelog.SemverChangelogParser.parse(markdown);
    }

    public static com.msp.dsl.gitdiffstat.GitDiffStatAnalyzer.DiffSummary analyzeGitDiffStat(String diffOutput) {
        return com.msp.dsl.gitdiffstat.GitDiffStatAnalyzer.analyze(diffOutput);
    }

    public static com.msp.dsl.makefile.MakefileTargetParser.ParsedMakefile parseMakefile(String content) {
        return com.msp.dsl.makefile.MakefileTargetParser.parse(content);
    }

    // ==================== 46–50. Batch 10 Expansion ====================
    public static com.msp.dsl.mavencoord.GradleMavenCoordsParser.Coords parseMavenCoords(String notation) {
        return com.msp.dsl.mavencoord.GradleMavenCoordsParser.parse(notation);
    }

    public static List<com.msp.dsl.pomreader.PomXmlDependencyReader.Dependency> readPomDependencies(String pomXml) {
        return com.msp.dsl.pomreader.PomXmlDependencyReader.readDependencies(pomXml);
    }

    public static Map<String, Map<String, String>> parseAndInterpolateIni(String iniContent) {
        return com.msp.dsl.iniinterp.IniSectionInterpolator.parseAndInterpolate(iniContent);
    }

    public static List<String> extractTemplateVariables(String template) {
        return com.msp.dsl.tplvars.TemplateVariableExtractor.extractAll(template);
    }

    public static com.msp.dsl.astguard.SafeEvalAstWhitelistGuard.CheckResult checkSafeExpression(
            String expression, java.util.Set<String> allowedIdentifiers) {
        return com.msp.dsl.astguard.SafeEvalAstWhitelistGuard.check(expression, allowedIdentifiers);
    }
}
