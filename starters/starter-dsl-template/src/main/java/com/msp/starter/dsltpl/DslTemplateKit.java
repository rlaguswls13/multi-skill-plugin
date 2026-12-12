package com.msp.starter.dsltpl;

import com.msp.dsl.cel.CelEvaluator;
import com.msp.dsl.cel.CelExpression;
import com.msp.dsl.convcommit.ConventionalCommit;
import com.msp.dsl.convcommit.ConventionalCommitParser;
import com.msp.dsl.convcommit.SemVerBump;
import com.msp.dsl.jmespath.JmesPathEngine;
import com.msp.dsl.jmespath.JmesPathExpression;
import com.msp.dsl.jqlite.JqFilter;
import com.msp.dsl.jqlite.JqLiteEngine;
import com.msp.dsl.jsonlogic.JsonLogicEvaluator;
import com.msp.dsl.mermaid.FlowchartBuilder;
import com.msp.dsl.mermaid.FlowchartDirection;
import com.msp.dsl.mermaid.MermaidDiagramBuilder;
import com.msp.dsl.mermaid.SequenceDiagramBuilder;
import com.msp.dsl.mustache.MustacheEngine;
import com.msp.dsl.mustache.MustacheTemplate;
import com.msp.dsl.pratt.Expr;
import com.msp.dsl.pratt.PrattExpressionParser;
import com.msp.dsl.propnav.PropertyNavigator;
import com.msp.dsl.propnav.PropertyPath;
import com.msp.dsl.rpn.ShuntingYardEvaluator;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified Facade Kit for {@code starter-dsl-template} aggregating all 10 pure Java 21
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
}
