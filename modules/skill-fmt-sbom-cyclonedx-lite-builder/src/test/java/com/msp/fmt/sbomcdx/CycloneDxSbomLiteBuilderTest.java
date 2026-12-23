package com.msp.fmt.sbomcdx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CycloneDxSbomLiteBuilderTest {

    @Test
    void buildsValidCycloneDx15Json() {
        var b = new CycloneDxSbomLiteBuilder()
                .addLibrary("skill-crypto", "2.0.0", "pkg:maven/com.msp/skill-crypto@2.0.0")
                .component("framework", "jdk-stdlib", "21", "");
        String json = b.toJson("my-app", "1.0.0");
        assertEquals(2, b.componentCount());
        assertTrue(json.contains("\"bomFormat\":\"CycloneDX\""));
        assertTrue(json.contains("\"specVersion\":\"1.5\""));
        assertTrue(json.contains("\"purl\":\"pkg:maven/com.msp/skill-crypto@2.0.0\""));
    }

    @Test
    void escapesJsonSpecialCharacters() {
        var b = new CycloneDxSbomLiteBuilder().addLibrary("lib\"quoted", "1\\0", "");
        String json = b.toJson("app\"1", "0.1");
        assertTrue(json.contains("lib\\\"quoted"));
        assertTrue(json.contains("1\\\\0"));
        assertFalse(json.contains("\"purl\""));
    }

    @Test
    void emitsEmptyComponentsArrayWhenNoneAdded() {
        String json = new CycloneDxSbomLiteBuilder().toJson("empty-app", "0.0.1");
        assertTrue(json.contains("\"components\":[]"));
    }
}
