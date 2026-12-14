package com.msp.fmt.xmlxpath;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class XmlXpathLiteEvaluatorTest {

    private static final String XML = """
            <catalog>
              <book id="1"><title>Java 21</title><price>30</price></book>
              <book id="2"><title>Gradle Guide</title><price>20</price></book>
            </catalog>
            """;

    @Test
    void evaluatesSingleStringAndAttributeXpath() {
        var eval = XmlXpathLiteEvaluator.ofXml(XML);
        assertEquals("Java 21", eval.evalString("/catalog/book[@id='1']/title"));
        assertEquals("2", eval.evalString("/catalog/book[2]/@id"));
    }

    @Test
    void evaluatesNodeListTextValues() {
        var eval = XmlXpathLiteEvaluator.ofXml(XML);
        assertEquals(List.of("Java 21", "Gradle Guide"), eval.evalTextList("//book/title"));
    }

    @Test
    void evaluatesBooleanAndNumericFunctions() {
        var eval = XmlXpathLiteEvaluator.ofXml(XML);
        assertTrue(eval.evalBoolean("count(//book) = 2"));
        assertEquals(50.0, eval.evalNumber("sum(//book/price)"), 1e-9);
    }

    @Test
    void blocksXxeInSourceXml() {
        String xxe = "<!DOCTYPE a [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><a>&xxe;</a>";
        assertThrows(IllegalArgumentException.class, () -> XmlXpathLiteEvaluator.ofXml(xxe));
    }

    @Test
    void throwsOnInvalidXpathExpression() {
        var eval = XmlXpathLiteEvaluator.ofXml("<a/>");
        assertThrows(IllegalArgumentException.class, () -> eval.evalString("///[invalid"));
    }
}
