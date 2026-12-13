package com.msp.dsl.handlebars;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HandlebarsEngineTest {

    @Test
    void escapesHtmlByDefaultAndAllowsRawTripleMustacheAndComments() {
        String tpl = "{{! header comment }}<h1>{{title}}</h1><div>{{{badge}}}</div>{{!-- footer --}}";
        String rendered = HandlebarsEngine.renderDefault(tpl, Map.of(
                "title", "<script>alert('xss')</script>",
                "badge", "<span class=\"ok\">PASS</span>"
        ));

        assertEquals("<h1>&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;</h1><div><span class=\"ok\">PASS</span></div>", rendered);
    }

    @Test
    void resolvesNestedDottedPathsAndHandlesMissingValuesGracefully() {
        Map<String, Object> ctx = Map.of(
                "user", Map.of("profile", Map.of("name", "Alice", "city", "Seoul"))
        );
        String rendered = HandlebarsEngine.renderDefault(
                "User: {{user.profile.name}} ({{user.profile.city}}) [{{user.missing}}]",
                ctx
        );
        assertEquals("User: Alice (Seoul) []", rendered);
    }

    @Test
    void evaluatesIfElseAndUnlessBlocks() {
        String tpl = "{{#if active}}ACTIVE{{else}}INACTIVE{{/if}}|{{#unless banned}}OK{{else}}BLOCKED{{/unless}}";
        assertEquals("ACTIVE|OK", HandlebarsEngine.renderDefault(tpl, Map.of("active", true, "banned", false)));
        assertEquals("INACTIVE|BLOCKED", HandlebarsEngine.renderDefault(tpl, Map.of("active", false, "banned", true)));
    }

    @Test
    void iteratesEachWithIndexFirstLastAndEmptyElseFallback() {
        String tpl = "{{#each items}}[{{@index}}:{{this}}{{#if @first}}(F){{/if}}{{#if @last}}(L){{/if}}]{{else}}EMPTY{{/each}}";
        assertEquals("[0:A(F)][1:B][2:C(L)]", HandlebarsEngine.renderDefault(tpl, Map.of("items", List.of("A", "B", "C"))));
        assertEquals("EMPTY", HandlebarsEngine.renderDefault(tpl, Map.of("items", List.of())));
    }

    @Test
    void supportsCustomInlineHelperWithHashArgumentsAndSafeString() {
        HandlebarsEngine engine = new HandlebarsEngine()
                .registerHelper("upper", (args, opts) -> String.valueOf(args.get(0)).toUpperCase(Locale.ROOT))
                .registerHelper("badge", (args, opts) -> {
                    String color = String.valueOf(opts.hash("color"));
                    return new SafeString("<b style=\"color:" + color + "\">" + args.get(0) + "</b>");
                });

        String rendered = engine.render(
                "{{upper user.name}} - {{badge status color=\"green\"}}",
                Map.of("user", Map.of("name", "alice"), "status", "READY")
        );
        assertEquals("ALICE - <b style=\"color:green\">READY</b>", rendered);
    }

    @Test
    void supportsCustomBlockHelperWithFnAndInverse() {
        HandlebarsEngine engine = new HandlebarsEngine()
                .registerHelper("ifEq", (args, opts) -> {
                    Object a = args.size() > 0 ? args.get(0) : null;
                    Object b = args.size() > 1 ? args.get(1) : null;
                    return (a != null && a.equals(b)) ? opts.fn() : opts.inverse();
                });

        String tpl = "{{#ifEq role \"ADMIN\"}}Welcome Admin {{name}}{{else}}Guest {{name}}{{/ifEq}}";
        assertEquals("Welcome Admin Kim", engine.render(tpl, Map.of("role", "ADMIN", "name", "Kim")));
        assertEquals("Guest Lee", engine.render(tpl, Map.of("role", "USER", "name", "Lee")));
    }

    @Test
    void iteratesMapWithKeyAndRejectsMalformedBlocks() {
        Map<String, Object> scores = new LinkedHashMap<>();
        scores.put("math", 95);
        scores.put("eng", 88);

        String rendered = HandlebarsEngine.renderDefault(
                "{{#each scores}}{{@key}}={{this}};{{/each}}",
                Map.of("scores", scores)
        );
        assertEquals("math=95;eng=88;", rendered);

        assertThrows(HandlebarsException.class, () -> HandlebarsEngine.renderDefault("{{#if x}}unclosed", Map.of()));
        assertThrows(HandlebarsException.class, () -> HandlebarsEngine.renderDefault("{{#if x}}oops{{/each}}", Map.of()));
    }
}
