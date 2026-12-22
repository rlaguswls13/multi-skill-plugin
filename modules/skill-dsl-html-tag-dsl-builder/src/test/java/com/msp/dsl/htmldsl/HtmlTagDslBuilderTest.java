package com.msp.dsl.htmldsl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HtmlTagDslBuilderTest {

    @Test
    void autoEscapesXssInTextAndAttributes() {
        String html = HtmlTagDslBuilder.el("div")
                .attr("title", "\" onmouseover=\"alert(1)")
                .text("<script>alert('xss')</script>")
                .render();

        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;"));
        assertTrue(html.contains("&quot; onmouseover=&quot;alert(1)"));
    }

    @Test
    void rendersNestedElementsAndVoidTags() {
        String html = HtmlTagDslBuilder.el("section")
                .child("h1", h -> h.text("Hi"))
                .child("img", img -> img.attr("src", "/a.png").attr("alt", "pic"))
                .render();
        assertEquals("<section><h1>Hi</h1><img src=\"/a.png\" alt=\"pic\"></section>", html);
    }

    @Test
    void rejectsInvalidTagOrAttributeNames() {
        assertThrows(IllegalArgumentException.class, () -> HtmlTagDslBuilder.el("bad tag"));
        assertThrows(IllegalArgumentException.class, () -> HtmlTagDslBuilder.el("div").attr("bad=attr", "x"));
    }
}
