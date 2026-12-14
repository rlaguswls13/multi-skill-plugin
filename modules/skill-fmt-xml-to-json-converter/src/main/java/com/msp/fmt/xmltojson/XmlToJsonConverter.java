package com.msp.fmt.xmltojson;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * XXE-safe deterministic XML to Map/JSON converter (attributes as {@code @name},
 * repeated sibling elements automatically promoted to JSON arrays) (Pure Java 21).
 */
public final class XmlToJsonConverter {

    private XmlToJsonConverter() {
    }

    public static Map<String, Object> toMap(String xml) {
        Objects.requireNonNull(xml, "xml");
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            Element root = doc.getDocumentElement();
            Map<String, Object> wrapper = new LinkedHashMap<>();
            wrapper.put(root.getTagName(), convertElement(root));
            return wrapper;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to convert XML: " + e.getMessage(), e);
        }
    }

    public static String toJson(String xml) {
        return encodeJson(toMap(xml));
    }

    @SuppressWarnings("unchecked")
    private static Object convertElement(Element el) {
        Map<String, Object> map = new LinkedHashMap<>();
        NamedNodeMap attrs = el.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Node a = attrs.item(i);
            map.put("@" + a.getNodeName(), a.getNodeValue());
        }

        List<Element> childElements = new ArrayList<>();
        StringBuilder textBuf = new StringBuilder();
        NodeList nodes = el.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node n = nodes.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                childElements.add((Element) n);
            } else if (n.getNodeType() == Node.TEXT_NODE || n.getNodeType() == Node.CDATA_SECTION_NODE) {
                textBuf.append(n.getNodeValue());
            }
        }

        String text = textBuf.toString().trim();
        if (childElements.isEmpty() && map.isEmpty()) {
            return text;
        }
        for (Element child : childElements) {
            String key = child.getTagName();
            Object val = convertElement(child);
            if (map.containsKey(key)) {
                Object existing = map.get(key);
                if (existing instanceof List<?> list) {
                    ((List<Object>) list).add(val);
                } else {
                    List<Object> arr = new ArrayList<>();
                    arr.add(existing);
                    arr.add(val);
                    map.put(key, arr);
                }
            } else {
                map.put(key, val);
            }
        }
        if (!text.isEmpty()) {
            map.put("#text", text);
        }
        return map;
    }

    private static String encodeJson(Object v) {
        if (v == null) return "null";
        if (v instanceof String s) {
            return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                    .replace("\n", "\\n").replace("\r", "\\r") + "\"";
        }
        if (v instanceof List<?> list) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(encodeJson(list.get(i)));
            }
            return sb.append("]").toString();
        }
        if (v instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            int idx = 0;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (idx++ > 0) sb.append(",");
                sb.append(encodeJson(String.valueOf(e.getKey()))).append(":").append(encodeJson(e.getValue()));
            }
            return sb.append("}").toString();
        }
        return v.toString();
    }
}
