# 🧩 starter-dsl-template

> **Compiler, AST, DSL, Template & Expression Engine Starter Bundle — Pratt Expression Parser, Mustache Template Engine, JsonLogic Rule Evaluator, Conventional Commits 1.0 Parser, and Mermaid Diagram Builder**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose DSL, template, expression, query, email layout, dynamic SQL, and PEG parser modules behind the unified `DslTemplateKit` facade.

## Included Modules
- `skill-dsl-pratt-expression-parser` — Extensible Pratt expression parser & evaluator (`+`, `-`, `*`, `/`, `^`, unary `-`/`!`, comparisons, `&&`/`||`, variables, built-in `max`/`min`/`abs` + custom functions)
- `skill-dsl-mustache-template-engine` — Pure Java Mustache template engine (`{{var}}` HTML-escaped, `{{{var}}}` raw, dotted paths, `{{#sec}}`, `{{^inv}}`, `{{! comment }}`)
- `skill-dsl-json-logic-rule-evaluator` — Standard JsonLogic business rule evaluator on `Map`/`List` ASTs (`var`, `if`, `==`, `!=`, `<`, `<=`, `>`, `>=`, `and`, `or`, `!`, `+`, `-`, `*`, `/`, `in`, `missing`)
- `skill-dsl-conventional-commit-parser` — Conventional Commits 1.0.0 parser (`type(scope)!: description`, body, footers, `BREAKING CHANGE:`) + SemVer bump calculator (`MAJOR`/`MINOR`/`PATCH`/`NONE`)
- `skill-dsl-mermaid-diagram-builder` — Fluent Mermaid diagram builder (`flowchart TD/LR` with nodes/edges/labels/subgraphs and `sequenceDiagram` with participants/actors/messages/notes) with safe label quoting
- `skill-dsl-shunting-yard-rpn-eval` — Dijkstra Shunting-Yard infix-to-RPN converter & stack evaluator (`+`, `-`, `*`, `/`, `%`, `^`, unary minus, parentheses, variables, `sin`/`cos`/`sqrt`/`abs`)
- `skill-dsl-cel-expression-lite` — Google CEL-lite safe policy expression evaluator (dot property access, `in` membership, `size()`, `startsWith()`, `endsWith()`, `contains()`, ternary `?:`, boolean ops)
- `skill-dsl-spel-property-navigator` — Safe object/Map/List graph path navigator (`a.b[0].c?.d`) with null-safe `?.`, indexing, Java record/getter access, and default fallback
- `skill-dsl-jmespath-query-engine` — JMESPath-lite JSON query engine over nested `Map`/`List` (projections `[*]`, filters `[?...]`, pipe `|`, multi-select hash, `length`/`sort_by`)
- `skill-dsl-jq-filter-lite-engine` — jq-lite streaming pipe filter engine (`.items[] | select(.active == true) | .name`, `keys`, `length`, `map(...)`)
- `skill-dsl-handlebars-helper-engine` — Lightweight Handlebars engine (`{{var}}` HTML-escaped, `{{{raw}}}`, nested paths, `#if`/`else`/`#unless`/`#each` with `@index`/`@first`/`@last`, `{{! comment }}`, custom inline/block helpers)
- `skill-dsl-jinja-control-template` — Jinja-style control template engine (`{{ expr | upper | trim | default('N/A') | join(', ') }}`, `{% if/elif/else %}`, `{% for %}`, `{% set %}`, comparisons, boolean logic, custom filters)
- `skill-dsl-email-mjml-layout-lite` — Lightweight MJML-to-HTML responsive email compiler (`<mjml>`, `<mj-head>`, `<mj-body>`, `<mj-section>`, `<mj-column>`, `<mj-text>`, `<mj-button>`, `<mj-image>`, `<mj-divider>`) with XXE/XSS/URL hardening
- `skill-dsl-sql-template-mybatis-lite` — MyBatis-lite dynamic SQL template binding engine (`<if>`, `<where>`, `<set>`, `<foreach>`) producing SQL-injection-safe `?` placeholders + ordered `List<Object>` bind parameters
- `skill-dsl-peg-parser-combinator` — Recursive-descent Packrat PEG parser combinator (`literal`, `regex`, `charRange`, `sequence`, `orderedChoice`, `zeroOrMore`, `oneOrMore`, `optional`, `andPredicate`, `notPredicate`, `map`, `lazy`) with O(N) `(ruleId, pos)` memoization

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

// 6. Shunting-Yard RPN Converter & Evaluator (Batch 2)
List<String> rpn = DslTemplateKit.toRpn("sqrt(abs(x)) + 2 ^ 3 ^ 2");
double rpnValue = DslTemplateKit.evalRpn("sqrt(abs(x)) + 2 ^ 3 ^ 2", Map.of("x", -16)); // 516.0

// 7. Google CEL-lite Policy Evaluator (Batch 2)
boolean allowed = DslTemplateKit.evalCelBoolean(
        "request.user.role == \"admin\" && \"write\" in request.user.scopes",
        Map.of("request", Map.of("user", Map.of("role", "admin", "scopes", List.of("read", "write"))))); // true

// 8. Safe SpEL-style Property Navigator (Batch 2)
String city = DslTemplateKit.navigatePropertyOrDefault(
        Map.of("a", Map.of("b", List.of(Map.of()))),
        "a.b[0].c?.d",
        "N/A"); // "N/A"

// 9. JMESPath-lite JSON Query Engine (Batch 2)
Object expensive = DslTemplateKit.searchJmesPath(
        "items[?price > 10] | sort_by(@, &price) | [*].name",
        Map.of("items", List.of(Map.of("name", "B", "price", 30), Map.of("name", "A", "price", 15)))); // ["A", "B"]

// 10. jq-lite Streaming Pipe Filter Engine (Batch 2)
List<Object> active = DslTemplateKit.evalJq(
        ".items[] | select(.active == true) | .name",
        Map.of("items", List.of(Map.of("name", "alpha", "active", true), Map.of("name", "beta", "active", false)))); // ["alpha"]

// 11. Handlebars Helper Engine (Batch 3)
var hbs = DslTemplateKit.newHandlebarsEngine()
        .registerHelper("upper", (args, opts) -> String.valueOf(args.get(0)).toUpperCase());
String greeting = hbs.render("Hello {{upper user.name}}! {{#each tags}}[{{@index}}:{{this}}]{{/each}}",
        Map.of("user", Map.of("name", "alice"), "tags", List.of("java", "dsl")));

// 12. Jinja Control Template Engine (Batch 3)
String jinjaOut = DslTemplateKit.renderJinja(
        "{% set label = name | trim | upper %}{{ label }}: {{ tags | join(', ') }}",
        Map.of("name", "  v2  ", "tags", List.of("fast", "safe")));

// 13. MJML Responsive Email Layout Compiler (Batch 3)
String emailHtml = DslTemplateKit.compileMjmlToHtml(
        "<mjml><mj-body><mj-section><mj-column><mj-text>Welcome!</mj-text></mj-column></mj-section></mj-body></mjml>");

// 14. MyBatis-lite Dynamic SQL Template Binding (Batch 3)
var bound = DslTemplateKit.bindSql(
        "SELECT * FROM orders <where><if test=\"status != null\">AND status = #{status}</if></where>",
        Map.of("status", "PAID")); // sql="SELECT * FROM orders WHERE status = ?", params=["PAID"]

// 15. Packrat PEG Parser Combinator (Batch 3)
var kvParser = com.msp.dsl.peg.Peg.sequence(
        DslTemplateKit.pegRegex("[a-z]+"), DslTemplateKit.pegLiteral("="), DslTemplateKit.pegRegex("[0-9]+"));
var kv = kvParser.parseFull("port=8080").valueOrThrow(); // ["port", "=", "8080"]
```

## Standalone JAR Extraction Guide
Each skill can also be built and embedded as an independent zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-dsl-pratt-expression-parser:jar
.\gradlew.bat :modules:skill-dsl-mustache-template-engine:jar
.\gradlew.bat :modules:skill-dsl-json-logic-rule-evaluator:jar
.\gradlew.bat :modules:skill-dsl-conventional-commit-parser:jar
.\gradlew.bat :modules:skill-dsl-mermaid-diagram-builder:jar
.\gradlew.bat :modules:skill-dsl-shunting-yard-rpn-eval:jar
.\gradlew.bat :modules:skill-dsl-cel-expression-lite:jar
.\gradlew.bat :modules:skill-dsl-spel-property-navigator:jar
.\gradlew.bat :modules:skill-dsl-jmespath-query-engine:jar
.\gradlew.bat :modules:skill-dsl-jq-filter-lite-engine:jar
.\gradlew.bat :modules:skill-dsl-handlebars-helper-engine:jar
.\gradlew.bat :modules:skill-dsl-jinja-control-template:jar
.\gradlew.bat :modules:skill-dsl-email-mjml-layout-lite:jar
.\gradlew.bat :modules:skill-dsl-sql-template-mybatis-lite:jar
.\gradlew.bat :modules:skill-dsl-peg-parser-combinator:jar
```
Built JAR artifacts are located at `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-dsl-regex-nfa-thompson-engine` | `ThompsonRegexEngine` | ReDoS-proof O(N*M) Thompson NFA regex engine |
| 17 | `skill-dsl-lexer-dfa-token-scanner` | `RuleBasedLexerScanner` | Longest-match lexical scanner with line/column tracking |
| 18 | `skill-dsl-ebnf-grammar-validator` | `EbnfGrammarValidator` | EBNF syntax, undefined symbol, reachability & left-recursion checker |
| 19 | `skill-dsl-boolean-search-query-ast` | `BooleanSearchQueryAst` | Boolean full-text search query parser (AND/OR/NOT, phrases, field:term) |
| 20 | `skill-dsl-cron-like-dsl-builder` | `CronDslBuilder` | Fluent human-readable DSL compiling to 5-field POSIX cron expressions |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-dsl-formula-excel-evaluator` | `ExcelFormulaEvaluator` | Excel 수식(`SUM`/`AVERAGE`/`IF`/셀 참조) 파서·평가기 |
| 22 | `skill-dsl-dependency-cell-recalc` | `DependencyCellRecalculator` | 스프레드시트 셀 의존성 DAG 연쇄 재계산 및 순환 감지기 |
| 23 | `skill-dsl-unit-price-formula-sandbox` | `UnitPriceFormulaSandbox` | 화이트리스트 변수·연산 예산 제한 단가 수식 샌드박스 |
| 24 | `skill-dsl-mustache-i18n-icu-formatter` | `IcuMessageFormatterLite` | ICU 스타일 `plural`/`select` 다국어 메시지 포맷터 |
| 25 | `skill-dsl-printf-named-formatter` | `NamedPrintfFormatter` | Python 스타일 이름 기반 `%(key)s` Printf 포맷터 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-dsl-code-formatter-pretty-print`: 중괄호 구조화 코드 프리티 프린터 (`DslTemplateKit.prettyPrintCode()`)
- `skill-dsl-source-map-v3-vlq-codec`: Source Map v3 Base64-VLQ 인코더/디코더 (`DslTemplateKit.encodeSourceMapVlq()`, `decodeSourceMapVlq()`)
- `skill-dsl-syntax-highlighter-html`: XSS 안전 HTML 문법 하이라이터 (`DslTemplateKit.highlightJavaHtml()`)
- `skill-dsl-java-record-code-generator`: Java 21 불변 `record` 소스코드 생성기 (`DslTemplateKit.generateJavaRecord()`)
- `skill-dsl-openapi-client-stub-gen`: OpenAPI 엔드포인트 기반 Java HTTP 클라이언트 스텁 생성기 (`DslTemplateKit.generateOpenApiClientStub()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-dsl-graphql-query-builder-dsl`: `DslTemplateKit.graphqlQuery(name)` — 타입 안전 플루언트 GraphQL 쿼리/뮤테이션 문자열 빌더
- `skill-dsl-plantuml-class-builder`: `DslTemplateKit.newPlantUmlBuilder()` — PlantUML 클래스 다이어그램 빌더
- `skill-dsl-markdown-document-builder`: `DslTemplateKit.newMarkdownBuilder()` — 제목·표·콜아웃·코드블록 안전 이스케이프 마크다운 빌더
- `skill-dsl-html-tag-dsl-builder`: `DslTemplateKit.htmlElement(tag)` — XSS 자동 이스케이프 적용 플루언트 HTML DOM 빌더
- `skill-dsl-xml-fluent-stream-builder`: `DslTemplateKit.xmlElement(name)` — 네임스페이스·CDATA 지원 스트리밍 XML 플루언트 빌더

## Batch 8 Expansion (Modules #36–#40)
- `skill-dsl-css-grid-flex-style-builder`: `DslTemplateKit.newCssBuilder()` — 프로그래매틱 CSS Grid/Flexbox 및 `@media` 스타일시트 빌더
- `skill-dsl-dockerfile-ast-linter`: `DslTemplateKit.lintDockerfile(src)` — Dockerfile 명령어 AST 파서 및 보안·캐시 베스트프랙티스 린터
- `skill-dsl-github-actions-yaml-linter`: `DslTemplateKit.lintGitHubActions(yaml)` — GitHub Actions SHA 피닝·권한·스크립트 인젝션·타임아웃 린터
- `skill-dsl-nginx-conf-block-parser`: `DslTemplateKit.parseNginxConf(conf)` — Nginx `server`/`location` 중첩 블록 AST 파서 및 문법 검증기
- `skill-dsl-crontab-file-parser-linter`: `DslTemplateKit.lintCrontab(text)` — 시스템 Crontab 환경변수·매크로·5필드 스케줄 일괄 파서/린터

## Batch 9 Expansion (Modules #41–#45)
- `skill-dsl-hosts-file-parser-editor`: `DslTemplateKit.parseHostsFile(text)` — `/etc/hosts` 주석 보존 안전 파서·편집기
- `skill-dsl-ssh-config-host-resolver`: `DslTemplateKit.parseSshConfig(text)` — `~/.ssh/config` `Host` 와일드카드 매칭 및 옵션 해석기
- `skill-dsl-semver-changelog-parser`: `DslTemplateKit.parseChangelog(md)` — Keep a Changelog 마크다운 파서·릴리스 노트 추출기
- `skill-dsl-git-diff-stat-analyzer`: `DslTemplateKit.analyzeGitDiffStat(diff)` — `git diff` 파일별 추가/삭제/Churn 통계 분석기
- `skill-dsl-makefile-target-parser`: `DslTemplateKit.parseMakefile(text)` — Makefile 타겟·의존성·`.PHONY` 규칙 추출 파서

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-dsl-gradle-coords-parser`: `DslTemplateKit.parseMavenCoords(notation)` — Gradle/Maven 좌표 파서·저장소 경로 생성기
- `skill-dsl-pom-xml-dependency-reader`: `DslTemplateKit.readPomDependencies(pomXml)` — XXE 차단 Maven `pom.xml` 의존성 리더
- `skill-dsl-ini-section-interpolator`: `DslTemplateKit.parseAndInterpolateIni(ini)` — 섹션 간 `${section.key}` 치환·순환 감지 INI 파서
- `skill-dsl-template-variable-extractor`: `DslTemplateKit.extractTemplateVariables(tpl)` — `{{var}}`/`${var}`/`{var}` 템플릿 변수 추출기
- `skill-dsl-safe-eval-ast-whitelist`: `DslTemplateKit.checkSafeExpression(expr, allowed)` — 위험 토큰/미허용 식별자 차단 수식 화이트리스트 가드
