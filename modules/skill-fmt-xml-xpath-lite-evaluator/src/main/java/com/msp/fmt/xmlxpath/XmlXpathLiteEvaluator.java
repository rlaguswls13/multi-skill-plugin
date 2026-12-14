package com.msp.fmt.xmlxpath;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * XXE-safe lightweight XPath 1.0 evaluator for XML documents (Pure Java 21).
 */
public final class XmlXpathLiteEvaluator {

    private final Document document;

    private XmlXpathLiteEvaluator(Document document) {
        this.document = document;
    }

    public static XmlXpathLiteEvaluator ofXml(String xml) {
        Objects.requireNonNull(xml, "xml");
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return new XmlXpathLiteEvaluator(dbf.newDocumentBuilder().parse(new InputSource(new StringReader(xml))));
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse XML: " + e.getMessage(), e);
        }
    }

    public String evalString(String xpathExpression) {
        try {
            return (String) XPathFactory.newInstance().newXPath()
                    .evaluate(Objects.requireNonNull(xpathExpression), document, XPathConstants.STRING);
        } catch (Exception e) {
            throw new IllegalArgumentException("XPath error: " + e.getMessage(), e);
        }
    }

    public List<String> evalTextList(String xpathExpression) {
        try {
            NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath()
                    .evaluate(Objects.requireNonNull(xpathExpression), document, XPathConstants.NODESET);
            List<String> out = new ArrayList<>(nodes.getLength());
            for (int i = 0; i < nodes.getLength(); i++) {
                out.add(nodes.item(i).getTextContent());
            }
            return List.copyOf(out);
        } catch (Exception e) {
            throw new IllegalArgumentException("XPath error: " + e.getMessage(), e);
        }
    }

    public boolean evalBoolean(String xpathExpression) {
        try {
            return Boolean.TRUE.equals(XPathFactory.newInstance().newXPath()
                    .evaluate(Objects.requireNonNull(xpathExpression), document, XPathConstants.BOOLEAN));
        } catch (Exception e) {
            throw new IllegalArgumentException("XPath error: " + e.getMessage(), e);
        }
    }

    public double evalNumber(String xpathExpression) {
        try {
            return ((Number) XPathFactory.newInstance().newXPath()
                    .evaluate(Objects.requireNonNull(xpathExpression), document, XPathConstants.NUMBER)).doubleValue();
        } catch (Exception e) {
            throw new IllegalArgumentException("XPath error: " + e.getMessage(), e);
        }
    }
}
