package com.msp.fmt.xmlc14n;

import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Lightweight W3C XML Canonicalization (C14N) sorting attributes lexicographically,
 * expanding self-closing tags, and optionally stripping comments (Pure Java 21, XXE-safe).
 */
public final class XmlCanonicalizerLite {

    private XmlCanonicalizerLite() {
    }

    public static String canonicalize(String xml) {
        return canonicalize(xml, false);
    }

    public static String canonicalize(String xml, boolean preserveComments) {
        Objects.requireNonNull(xml, "xml");
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setNamespaceAware(true);
            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            StringBuilder sb = new StringBuilder();
            writeNode(doc.getDocumentElement(), sb, preserveComments);
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to canonicalize XML: " + e.getMessage(), e);
        }
    }

    private static void writeNode(Node node, StringBuilder sb, boolean preserveComments) {
        switch (node.getNodeType()) {
            case Node.ELEMENT_NODE -> {
                Element el = (Element) node;
                sb.append('<').append(el.getTagName());
                TreeMap<String, String> sortedAttrs = new TreeMap<>();
                NamedNodeMap attrs = el.getAttributes();
                for (int i = 0; i < attrs.getLength(); i++) {
                    Attr a = (Attr) attrs.item(i);
                    sortedAttrs.put(a.getName(), a.getValue());
                }
                for (var e : sortedAttrs.entrySet()) {
                    sb.append(' ').append(e.getKey()).append("=\"").append(escapeAttr(e.getValue())).append('"');
                }
                sb.append('>');
                NodeList children = el.getChildNodes();
                for (int i = 0; i < children.getLength(); i++) {
                    writeNode(children.item(i), sb, preserveComments);
                }
                sb.append("</").append(el.getTagName()).append('>');
            }
            case Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> sb.append(escapeText(node.getNodeValue()));
            case Node.COMMENT_NODE -> {
                if (preserveComments) {
                    sb.append("<!--").append(node.getNodeValue()).append("-->");
                }
            }
            default -> {
                // ignore PIs or other nodes
            }
        }
    }

    private static String escapeText(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\r", "&#xD;");
    }

    private static String escapeAttr(String s) {
        return escapeText(s).replace("\"", "&quot;").replace("\t", "&#x9;").replace("\n", "&#xA;");
    }
}
