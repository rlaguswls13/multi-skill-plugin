package com.msp.fmt.xmlc14n;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class XmlCanonicalizerLiteTest {

    @Test
    void sortsAttributesAndExpandsSelfClosingTags() {
        String c14n = XmlCanonicalizerLite.canonicalize("<root z=\"2\" a=\"1\"><empty/></root>");
        assertEquals("<root a=\"1\" z=\"2\"><empty></empty></root>", c14n);
    }

    @Test
    void stripsCommentsByDefaultAndCanPreserveThem() {
        String xml = "<doc><!--secret-->hi</doc>";
        assertEquals("<doc>hi</doc>", XmlCanonicalizerLite.canonicalize(xml, false));
        assertEquals("<doc><!--secret-->hi</doc>", XmlCanonicalizerLite.canonicalize(xml, true));
    }

    @Test
    void normalizesTextAndCdataEquivalently() {
        String a = XmlCanonicalizerLite.canonicalize("<msg><![CDATA[1 < 2 & 3]]></msg>");
        String b = XmlCanonicalizerLite.canonicalize("<msg>1 &lt; 2 &amp; 3</msg>");
        assertEquals(a, b);
    }

    @Test
    void producesIdenticalOutputRegardlessOfAttributeOrder() {
        String c1 = XmlCanonicalizerLite.canonicalize("<item c=\"3\" b=\"2\" a=\"1\"/>");
        String c2 = XmlCanonicalizerLite.canonicalize("<item a=\"1\" c=\"3\" b=\"2\"></item>");
        assertEquals(c1, c2);
    }

    @Test
    void blocksXxeDoctypeDeclaration() {
        String xxe = "<!DOCTYPE foo [<!ENTITY x \"y\">]><foo>&x;</foo>";
        assertThrows(IllegalArgumentException.class, () -> XmlCanonicalizerLite.canonicalize(xxe));
    }
}
