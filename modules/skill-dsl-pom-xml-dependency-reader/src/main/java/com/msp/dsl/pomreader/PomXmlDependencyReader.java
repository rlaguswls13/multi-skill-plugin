package com.msp.dsl.pomreader;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * XXE-safe pure Java 21 Maven pom.xml dependency section reader.
 */
public final class PomXmlDependencyReader {

    public record Dependency(String groupId, String artifactId, String version, String scope) {
    }

    private PomXmlDependencyReader() {
    }

    public static List<Dependency> readDependencies(String pomXml) {
        Objects.requireNonNull(pomXml, "pomXml must not be null");
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(pomXml)));
            NodeList deps = doc.getElementsByTagName("dependency");
            List<Dependency> out = new ArrayList<>();
            for (int i = 0; i < deps.getLength(); i++) {
                Element el = (Element) deps.item(i);
                out.add(new Dependency(
                        text(el, "groupId", ""),
                        text(el, "artifactId", ""),
                        text(el, "version", ""),
                        text(el, "scope", "compile")));
            }
            return List.copyOf(out);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse pom.xml: " + e.getMessage(), e);
        }
    }

    private static String text(Element parent, String tag, String fallback) {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() == 0) return fallback;
        String val = list.item(0).getTextContent();
        return val == null || val.isBlank() ? fallback : val.trim();
    }
}
