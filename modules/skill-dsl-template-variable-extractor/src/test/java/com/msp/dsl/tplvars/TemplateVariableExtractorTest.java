package com.msp.dsl.tplvars;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateVariableExtractorTest {

    @Test
    void extractsUniqueVariablesAcrossSyntaxes() {
        String tpl = "Hi {{user.name}}, env=${ENV:-prod}, id={orderId}, again={{user.name}}";
        assertEquals(List.of("user.name", "ENV", "orderId"), TemplateVariableExtractor.extractAll(tpl));
    }

    @Test
    void identifiesMissingVariables() {
        var missing = TemplateVariableExtractor.findMissing("{{a}} and ${b}", Set.of("a"));
        assertEquals(List.of("b"), missing);
    }

    @Test
    void returnsEmptyForPlainText() {
        assertTrue(TemplateVariableExtractor.extractAll("no placeholders here").isEmpty());
    }
}
