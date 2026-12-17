package com.msp.crypto.saml;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure Java XXE-safe SAML 2.0 Assertion XML parser.
 * Extracts Issuer, NameID, Conditions (NotBefore, NotOnOrAfter, Audience),
 * and AttributeStatement values while disallowing DOCTYPE / external entities.
 */
public final class SamlAssertionXmlParser {

    private static final String SAML_ASSERTION_NS = "urn:oasis:names:tc:SAML:2.0:assertion";

    public record SamlAssertion(
            String id,
            String issuer,
            String nameId,
            Instant notBefore,
            Instant notOnOrAfter,
            List<String> audiences,
            Map<String, List<String>> attributes
    ) {
        public SamlAssertion {
            audiences = audiences == null ? List.of() : List.copyOf(audiences);
            Map<String, List<String>> copy = new LinkedHashMap<>();
            if (attributes != null) {
                attributes.forEach((k, v) -> copy.put(k, List.copyOf(v)));
            }
            attributes = Collections.unmodifiableMap(copy);
        }

        public boolean isValidAt(Instant instant, String expectedAudience) {
            if (notBefore != null && instant.isBefore(notBefore)) {
                return false;
            }
            if (notOnOrAfter != null && !instant.isBefore(notOnOrAfter)) {
                return false;
            }
            if (expectedAudience != null && !expectedAudience.isBlank()) {
                return audiences.contains(expectedAudience);
            }
            return true;
        }
    }

    private SamlAssertionXmlParser() {
    }

    public static SamlAssertion parse(String xml) {
        if (xml == null || xml.isBlank()) {
            throw new IllegalArgumentException("SAML XML must not be blank");
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(xml)));

            Element assertion = findFirstElement(doc, "Assertion");
            if (assertion == null) {
                throw new IllegalArgumentException("No SAML Assertion element found");
            }
            String id = nonBlankOrNull(assertion.getAttribute("ID"));
            String issuer = textOfFirst(assertion, "Issuer");
            String nameId = textOfFirst(assertion, "NameID");

            Instant notBefore = null;
            Instant notOnOrAfter = null;
            List<String> audiences = new ArrayList<>();
            Element conditions = findFirstElement(assertion, "Conditions");
            if (conditions != null) {
                String nb = nonBlankOrNull(conditions.getAttribute("NotBefore"));
                String nooa = nonBlankOrNull(conditions.getAttribute("NotOnOrAfter"));
                if (nb != null) notBefore = Instant.parse(nb);
                if (nooa != null) notOnOrAfter = Instant.parse(nooa);
                NodeList audNodes = elementsByLocalName(conditions, "Audience");
                for (int i = 0; i < audNodes.getLength(); i++) {
                    String aud = audNodes.item(i).getTextContent().trim();
                    if (!aud.isEmpty()) {
                        audiences.add(aud);
                    }
                }
            }

            Map<String, List<String>> attrs = new LinkedHashMap<>();
            NodeList attrNodes = elementsByLocalName(assertion, "Attribute");
            for (int i = 0; i < attrNodes.getLength(); i++) {
                Element attrEl = (Element) attrNodes.item(i);
                String name = nonBlankOrNull(attrEl.getAttribute("Name"));
                if (name == null) continue;
                List<String> vals = attrs.computeIfAbsent(name, k -> new ArrayList<>());
                NodeList valNodes = elementsByLocalName(attrEl, "AttributeValue");
                for (int j = 0; j < valNodes.getLength(); j++) {
                    vals.add(valNodes.item(j).getTextContent().trim());
                }
            }

            return new SamlAssertion(id, issuer, nameId, notBefore, notOnOrAfter, audiences, attrs);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse SAML assertion XML: " + e.getMessage(), e);
        }
    }

    private static Element findFirstElement(Document doc, String localName) {
        NodeList list = doc.getElementsByTagNameNS(SAML_ASSERTION_NS, localName);
        if (list.getLength() > 0) return (Element) list.item(0);
        list = doc.getElementsByTagName(localName);
        return list.getLength() > 0 ? (Element) list.item(0) : null;
    }

    private static Element findFirstElement(Element parent, String localName) {
        NodeList list = elementsByLocalName(parent, localName);
        return list.getLength() > 0 ? (Element) list.item(0) : null;
    }

    private static NodeList elementsByLocalName(Element parent, String localName) {
        NodeList list = parent.getElementsByTagNameNS(SAML_ASSERTION_NS, localName);
        return list.getLength() > 0 ? list : parent.getElementsByTagName(localName);
    }

    private static String textOfFirst(Element parent, String localName) {
        Element el = findFirstElement(parent, localName);
        return el == null ? null : nonBlankOrNull(el.getTextContent().trim());
    }

    private static String nonBlankOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
