package com.msp.fmt.xmlxxe;

import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.stream.XMLStreamReader;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class XxeSafeXmlFactoryTest {

    private static final String XXE = "<!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><foo>&xxe;</foo>";

    @Test
    void parsesBenignXmlSafelyViaDom() {
        var doc = XxeSafeXmlFactory.parseSafeDom("<order><id>42</id></order>");
        assertEquals("order", doc.getDocumentElement().getTagName());
        assertEquals("42", doc.getElementsByTagName("id").item(0).getTextContent());
    }

    @Test
    void blocksXxeInDomParser() {
        assertThrows(IllegalArgumentException.class, () -> XxeSafeXmlFactory.parseSafeDom(XXE));
    }

    @Test
    void blocksXxeInSaxParser() {
        var spf = XxeSafeXmlFactory.newSaxParserFactory();
        assertThrows(Exception.class, () ->
                spf.newSAXParser().parse(new InputSource(new StringReader(XXE)), new DefaultHandler()));
    }

    @Test
    void disablesDtdInStaxFactory() throws Exception {
        var xif = XxeSafeXmlFactory.newStaxInputFactory();
        assertEquals(Boolean.FALSE, xif.getProperty(javax.xml.stream.XMLInputFactory.SUPPORT_DTD));
        XMLStreamReader reader = xif.createXMLStreamReader(new StringReader("<ok>1</ok>"));
        assertTrue(reader.hasNext());
        reader.close();
    }

    @Test
    void createsHardenedTransformerFactory() throws Exception {
        var tf = XxeSafeXmlFactory.newTransformerFactory();
        assertNotNull(tf.newTransformer());
    }
}
