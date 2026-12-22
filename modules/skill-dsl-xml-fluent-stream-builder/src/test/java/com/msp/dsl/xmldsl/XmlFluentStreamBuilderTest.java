package com.msp.dsl.xmldsl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class XmlFluentStreamBuilderTest {

    @Test
    void buildsNamespacedXmlDocumentWithCdataAndSelfClosingTag() {
        String xml = XmlFluentStreamBuilder.element("order")
                .namespace(null, "https://example.com/ns")
                .attr("id", "42")
                .child("note", n -> n.cdata("a < b & c"))
                .child("empty", null)
                .renderDocument();

        assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"));
        assertTrue(xml.contains("<order xmlns=\"https://example.com/ns\" id=\"42\">"));
        assertTrue(xml.contains("<note><![CDATA[a < b & c]]></note>"));
        assertTrue(xml.contains("<empty/>"));
    }

    @Test
    void escapesTextAndSplitsCdataEndSequence() {
        String xml = XmlFluentStreamBuilder.element("msg")
                .text("1 < 2 & 3")
                .cdata("bad]]>end")
                .render();
        assertTrue(xml.contains("1 &lt; 2 &amp; 3"));
        assertTrue(xml.contains("]]]]><![CDATA[>"));
    }

    @Test
    void rejectsInvalidElementName() {
        assertThrows(IllegalArgumentException.class, () -> XmlFluentStreamBuilder.element("123bad"));
    }
}
