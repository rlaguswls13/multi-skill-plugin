package com.msp.starter.dsltpl;

import com.msp.dsl.convcommit.ConventionalCommit;
import com.msp.dsl.convcommit.ConventionalCommitParser;
import com.msp.dsl.convcommit.SemVerBump;
import com.msp.dsl.jsonlogic.JsonLogicEvaluator;
import com.msp.dsl.mermaid.FlowchartBuilder;
import com.msp.dsl.mermaid.FlowchartDirection;
import com.msp.dsl.mermaid.MermaidDiagramBuilder;
import com.msp.dsl.mermaid.SequenceDiagramBuilder;
import com.msp.dsl.mustache.MustacheEngine;
import com.msp.dsl.mustache.MustacheTemplate;
import com.msp.dsl.pratt.Expr;
import com.msp.dsl.pratt.PrattExpressionParser;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified Facade Kit for {@code starter-dsl-template} aggregating all 5 pure Java 21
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
}
