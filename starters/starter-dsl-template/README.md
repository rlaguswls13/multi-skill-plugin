# 🧩 starter-dsl-template

> **Compiler, AST, DSL, Template & Expression Engine Starter Bundle — Pratt Expression Parser, Mustache Template Engine, JsonLogic Rule Evaluator, Conventional Commits 1.0 Parser, and Mermaid Diagram Builder**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose DSL, template, and AST modules behind the unified `DslTemplateKit` facade.

## Included Modules
- `skill-dsl-pratt-expression-parser` — Extensible Pratt expression parser & evaluator (`+`, `-`, `*`, `/`, `^`, unary `-`/`!`, comparisons, `&&`/`||`, variables, built-in `max`/`min`/`abs` + custom functions)
- `skill-dsl-mustache-template-engine` — Pure Java Mustache template engine (`{{var}}` HTML-escaped, `{{{var}}}` raw, dotted paths, `{{#sec}}`, `{{^inv}}`, `{{! comment }}`)
- `skill-dsl-json-logic-rule-evaluator` — Standard JsonLogic business rule evaluator on `Map`/`List` ASTs (`var`, `if`, `==`, `!=`, `<`, `<=`, `>`, `>=`, `and`, `or`, `!`, `+`, `-`, `*`, `/`, `in`, `missing`)
- `skill-dsl-conventional-commit-parser` — Conventional Commits 1.0.0 parser (`type(scope)!: description`, body, footers, `BREAKING CHANGE:`) + SemVer bump calculator (`MAJOR`/`MINOR`/`PATCH`/`NONE`)
- `skill-dsl-mermaid-diagram-builder` — Fluent Mermaid diagram builder (`flowchart TD/LR` with nodes/edges/labels/subgraphs and `sequenceDiagram` with participants/actors/messages/notes) with safe label quoting

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-dsl-template:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-dsl-template:2.0.0'
}
```

## Quick Start (`DslTemplateKit`)
```java
import com.msp.dsl.convcommit.ConventionalCommit;
import com.msp.dsl.mermaid.ArrowType;
import com.msp.dsl.mermaid.NodeShape;
import com.msp.starter.dsltpl.DslTemplateKit;

import java.util.List;
import java.util.Map;

// 1. Pratt Expression Parser & Evaluator
double total = DslTemplateKit.evalDouble(
        "max(0, price * qty - discount)",
        Map.of("price", 15000, "qty", 2, "discount", 3000)); // 27000.0

// 2. Mustache Template Engine
String html = DslTemplateKit.renderTemplate(
        "Hello {{user.name}}! {{#tags}}#{{.}} {{/tags}}",
        Map.of("user", Map.of("name", "Alice"), "tags", List.of("java21", "dsl")));

// 3. JsonLogic Rule Evaluator
Map<String, Object> rule = Map.of(
        "and", List.of(
                Map.of(">=", List.of(Map.of("var", "order.total"), 50000)),
                Map.of("in", List.of("VIP", Map.of("var", "user.roles")))
        ));
boolean eligible = DslTemplateKit.evaluateRuleAsBoolean(rule, Map.of(
        "order", Map.of("total", 65000),
        "user", Map.of("roles", List.of("VIP")))); // true

// 4. Conventional Commits 1.0 & SemVer Calculator
List<ConventionalCommit> commits = List.of(
        DslTemplateKit.parseCommit("feat(api): add batch endpoint"),
        DslTemplateKit.parseCommit("fix(auth): handle clock skew"));
String nextVersion = DslTemplateKit.calculateNextVersion("1.2.0", commits); // "1.3.0"

// 5. Fluent Mermaid Diagram Builder
String flowchart = DslTemplateKit.flowchartLr()
        .node("in", "Input (JSON)", NodeShape.STADIUM)
        .node("eval", "Rule Engine", NodeShape.DIAMOND)
        .edge("in", "eval", "Parse & Apply")
        .buildMarkdown();

String sequence = DslTemplateKit.sequenceDiagram()
        .participant("client", "Web Client")
        .participant("api", "Order API")
        .message("client", "api", "POST /checkout", ArrowType.SOLID_ARROW)
        .noteRightOf("api", "Evaluate pricing formula")
        .buildMarkdown();
```

## Standalone JAR Extraction Guide
Each skill can also be built and embedded as an independent zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-dsl-pratt-expression-parser:jar
.\gradlew.bat :modules:skill-dsl-mustache-template-engine:jar
.\gradlew.bat :modules:skill-dsl-json-logic-rule-evaluator:jar
.\gradlew.bat :modules:skill-dsl-conventional-commit-parser:jar
.\gradlew.bat :modules:skill-dsl-mermaid-diagram-builder:jar
```
Built JAR artifacts are located at `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
