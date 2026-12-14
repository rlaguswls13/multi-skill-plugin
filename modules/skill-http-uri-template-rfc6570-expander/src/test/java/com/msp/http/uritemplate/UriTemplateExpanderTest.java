package com.msp.http.uritemplate;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UriTemplateExpanderTest {

    @Test
    void expandsSimplePathAndQueryTemplates() {
        String uri = UriTemplateExpander.expand(
                "https://api.example.com/v1{/org,repo}/issues{?state,labels*}",
                Map.of("org", "msp", "repo", "core", "state", "open", "labels", List.of("bug", "p1")));
        assertEquals("https://api.example.com/v1/msp/core/issues?state=open&labels=bug&labels=p1", uri);
    }

    @Test
    void supportsReservedPrefixAndFragmentOperators() {
        assertEquals("https://ex.com/a/b/c#sec",
                UriTemplateExpander.expand("https://ex.com/{+path}{#frag}", Map.of("path", "a/b/c", "frag", "sec")));
        assertEquals("hel", UriTemplateExpander.expand("{var:3}", Map.of("var", "hello")));
    }

    @Test
    void omitsMissingVariablesAndRejectsUnclosedBrace() {
        assertEquals("/items", UriTemplateExpander.expand("/items{?page,size}", Map.of()));
        assertThrows(IllegalArgumentException.class, () -> UriTemplateExpander.expand("/items/{id", Map.of()));
    }
}
