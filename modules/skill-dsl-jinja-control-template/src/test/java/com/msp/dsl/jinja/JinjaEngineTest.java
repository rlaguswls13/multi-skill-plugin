package com.msp.dsl.jinja;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JinjaEngineTest {

    @Test
    void appliesChainedFilterPipelinesIncludingDefaultAndJoin() {
        String tpl = "Name: {{ name | trim | upper }} | Nick: {{ nick | default('N/A') }} | Tags: {{ tags | sort | join(', ') }}";
        String out = JinjaEngine.renderDefault(tpl, Map.of(
                "name", "  alice  ",
                "tags", List.of("java", "dsl", "template")
        ));
        assertEquals("Name: ALICE | Nick: N/A | Tags: dsl, java, template", out);
    }

    @Test
    void evaluatesIfElifElseWithComparisonsAndBooleanLogic() {
        String tpl = "{% if score >= 90 and active %}A{% elif score >= 80 or bonus %}B{% elif not active %}INACTIVE{% else %}C{% endif %}";
        assertEquals("A", JinjaEngine.renderDefault(tpl, Map.of("score", 95, "active", true, "bonus", false)));
        assertEquals("B", JinjaEngine.renderDefault(tpl, Map.of("score", 70, "active", true, "bonus", true)));
        assertEquals("INACTIVE", JinjaEngine.renderDefault(tpl, Map.of("score", 50, "active", false, "bonus", false)));
        assertEquals("C", JinjaEngine.renderDefault(tpl, Map.of("score", 50, "active", true, "bonus", false)));
    }

    @Test
    void iteratesForLoopsWithLoopMetadataAndEmptyElse() {
        String tpl = "{% for item in items %}{{ loop.index }}.{{ item }}{% if not loop.last %}, {% endif %}{% else %}NONE{% endfor %}";
        assertEquals("1.alpha, 2.beta, 3.gamma", JinjaEngine.renderDefault(tpl, Map.of("items", List.of("alpha", "beta", "gamma"))));
        assertEquals("NONE", JinjaEngine.renderDefault(tpl, Map.of("items", List.of())));
    }

    @Test
    void supportsSetVariableArithmeticAndMembershipOperator() {
        String tpl = "{% set total = price * qty - discount %}Total={{ total }}{% if 'VIP' in roles %} (VIP){% endif %}";
        String out = JinjaEngine.renderDefault(tpl, Map.of(
                "price", 12000,
                "qty", 2,
                "discount", 4000,
                "roles", List.of("USER", "VIP")
        ));
        assertEquals("Total=20000 (VIP)", out);
    }

    @Test
    void supportsCustomFilterRegistrationAndHtmlEscape() {
        JinjaEngine engine = new JinjaEngine()
                .registerFilter("currency", (val, args) -> {
                    String sym = args.isEmpty() ? "$" : String.valueOf(args.get(0));
                    return sym + String.format("%,d", ((Number) val).longValue());
                });

        String out = engine.render(
                "{# price summary #}{{ amount | currency('KRW ') }} - {{ note | escape }}",
                Map.of("amount", 55000, "note", "<b>Sale</b>")
        );
        assertEquals("KRW 55,000 - &lt;b&gt;Sale&lt;/b&gt;", out);
    }

    @Test
    void rejectsMalformedTemplatesAndUnknownFilters() {
        assertThrows(JinjaException.class, () -> JinjaEngine.renderDefault("{% if x %}unclosed", Map.of("x", true)));
        assertThrows(JinjaException.class, () -> JinjaEngine.renderDefault("{{ x | nonexistent }}", Map.of("x", "hi")));
        assertThrows(JinjaException.class, () -> JinjaEngine.renderDefault("{{ 10 / 0 }}", Map.of()));
    }
}
