package com.msp.dsl.mustache;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MustacheEngineTest {

    @Test
    void escapesHtmlByDefaultAndAllowsTripleMustacheRaw() {
        String tpl = "Escaped: {{payload}} | Raw: {{{payload}}}";
        String out = MustacheEngine.render(tpl, Map.of("payload", "<script>alert('xss' & \"1\")</script>"));
        assertEquals(
                "Escaped: &lt;script&gt;alert(&#39;xss&#39; &amp; &quot;1&quot;)&lt;/script&gt; | Raw: <script>alert('xss' & \"1\")</script>",
                out
        );
    }

    @Test
    void resolvesDottedPathsAndMissingVariablesAsEmpty() {
        Map<String, Object> ctx = Map.of(
                "user", Map.of(
                        "name", "Alice",
                        "address", Map.of("city", "Seoul")
                )
        );
        String out = MustacheEngine.render("{{user.name}} lives in {{user.address.city}} ({{user.missing}}).", ctx);
        assertEquals("Alice lives in Seoul ().", out);
    }

    @Test
    void rendersListSectionsWithNestedMapsAndParentFallback() {
        Map<String, Object> ctx = Map.of(
                "currency", "KRW",
                "items", List.of(
                        Map.of("name", "Coffee", "price", 4500),
                        Map.of("name", "Cake", "price", 6500)
                )
        );
        String tpl = "{{#items}}[{{name}}: {{price}} {{currency}}]{{/items}}";
        assertEquals("[Coffee: 4500 KRW][Cake: 6500 KRW]", MustacheEngine.render(tpl, ctx));
    }

    @Test
    void rendersImplicitIteratorForPrimitiveLists() {
        String tpl = "{{#tags}}#{{.}} {{/tags}}";
        assertEquals("#java #dsl #mustache ", MustacheEngine.render(tpl, Map.of("tags", List.of("java", "dsl", "mustache"))));
    }

    @Test
    void handlesTruthyFalsySectionsAndInvertedSections() {
        String tpl = "{{#items}}Found!{{/items}}{{^items}}No items available.{{/items}}";
        assertEquals("No items available.", MustacheEngine.render(tpl, Map.of("items", List.of())));
        assertEquals("No items available.", MustacheEngine.render(tpl, Map.of()));
        assertEquals("Found!", MustacheEngine.render(tpl, Map.of("items", List.of("x"))));

        String boolTpl = "{{#enabled}}ON{{/enabled}}{{^enabled}}OFF{{/enabled}}";
        assertEquals("ON", MustacheEngine.render(boolTpl, Map.of("enabled", true)));
        assertEquals("OFF", MustacheEngine.render(boolTpl, Map.of("enabled", false)));
    }

    @Test
    void stripsCommentsCompletely() {
        String tpl = "Hello{{! ignore this comment }} {{name}}!";
        assertEquals("Hello World!", MustacheEngine.render(tpl, Map.of("name", "World")));
    }

    @Test
    void throwsMustacheExceptionOnMalformedTemplates() {
        assertThrows(MustacheException.class, () -> MustacheEngine.compile("{{#open}}missing close"));
        assertThrows(MustacheException.class, () -> MustacheEngine.compile("{{#a}}{{/b}}"));
        assertThrows(MustacheException.class, () -> MustacheEngine.compile("{{/orphan}}"));
        assertThrows(MustacheException.class, () -> MustacheEngine.compile("{{unclosed"));
        assertThrows(MustacheException.class, () -> MustacheEngine.compile("{{{unclosed}}"));
    }
}
