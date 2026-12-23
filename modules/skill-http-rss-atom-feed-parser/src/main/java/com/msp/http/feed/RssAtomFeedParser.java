package com.msp.http.feed;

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
 * XXE-safe lightweight RSS 2.0 and Atom 1.0 syndication feed parser and builder.
 */
public final class RssAtomFeedParser {

    public enum FeedType { RSS_2_0, ATOM_1_0 }

    public record FeedItem(String title, String link, String id, String published, String summary) {
    }

    public record Feed(FeedType type, String title, String link, String description, List<FeedItem> items) {
    }

    private RssAtomFeedParser() {
    }

    public static Feed parse(String xml) {
        Objects.requireNonNull(xml, "xml must not be null");
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setNamespaceAware(true);
            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            Element root = doc.getDocumentElement();
            String rootName = root.getLocalName() != null ? root.getLocalName() : root.getTagName();
            if ("rss".equalsIgnoreCase(rootName)) {
                return parseRss(root);
            } else if ("feed".equalsIgnoreCase(rootName)) {
                return parseAtom(root);
            }
            throw new IllegalArgumentException("Unsupported feed root element: " + rootName);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse feed XML: " + e.getMessage(), e);
        }
    }

    public static String buildRss2(String title, String link, String description, List<FeedItem> items) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<rss version=\"2.0\">\n<channel>\n");
        sb.append("  <title>").append(esc(title)).append("</title>\n");
        sb.append("  <link>").append(esc(link)).append("</link>\n");
        sb.append("  <description>").append(esc(description)).append("</description>\n");
        for (FeedItem it : items) {
            sb.append("  <item>\n");
            sb.append("    <title>").append(esc(it.title())).append("</title>\n");
            sb.append("    <link>").append(esc(it.link())).append("</link>\n");
            if (it.id() != null) sb.append("    <guid>").append(esc(it.id())).append("</guid>\n");
            if (it.published() != null) sb.append("    <pubDate>").append(esc(it.published())).append("</pubDate>\n");
            if (it.summary() != null) sb.append("    <description>").append(esc(it.summary())).append("</description>\n");
            sb.append("  </item>\n");
        }
        sb.append("</channel>\n</rss>\n");
        return sb.toString();
    }

    private static Feed parseRss(Element root) {
        NodeList channels = root.getElementsByTagName("channel");
        if (channels.getLength() == 0) {
            throw new IllegalArgumentException("RSS feed missing <channel>");
        }
        Element channel = (Element) channels.item(0);
        String title = childText(channel, "title");
        String link = childText(channel, "link");
        String desc = childText(channel, "description");
        NodeList itemNodes = channel.getElementsByTagName("item");
        List<FeedItem> items = new ArrayList<>();
        for (int i = 0; i < itemNodes.getLength(); i++) {
            Element it = (Element) itemNodes.item(i);
            items.add(new FeedItem(
                    childText(it, "title"),
                    childText(it, "link"),
                    childText(it, "guid"),
                    childText(it, "pubDate"),
                    childText(it, "description")
            ));
        }
        return new Feed(FeedType.RSS_2_0, title, link, desc, List.copyOf(items));
    }

    private static Feed parseAtom(Element root) {
        String title = childText(root, "title");
        String link = atomLink(root);
        String subtitle = childText(root, "subtitle");
        NodeList entries = root.getElementsByTagNameNS("*", "entry");
        List<FeedItem> items = new ArrayList<>();
        for (int i = 0; i < entries.getLength(); i++) {
            Element e = (Element) entries.item(i);
            String pub = childText(e, "updated");
            if (pub.isEmpty()) pub = childText(e, "published");
            items.add(new FeedItem(
                    childText(e, "title"),
                    atomLink(e),
                    childText(e, "id"),
                    pub,
                    childText(e, "summary")
            ));
        }
        return new Feed(FeedType.ATOM_1_0, title, link, subtitle, List.copyOf(items));
    }

    private static String atomLink(Element parent) {
        NodeList links = parent.getElementsByTagNameNS("*", "link");
        for (int i = 0; i < links.getLength(); i++) {
            Element l = (Element) links.item(i);
            if (l.getParentNode() == parent && l.hasAttribute("href")) {
                return l.getAttribute("href");
            }
        }
        return "";
    }

    private static String childText(Element parent, String localName) {
        var children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i) instanceof Element el) {
                String name = el.getLocalName() != null ? el.getLocalName() : el.getTagName();
                if (localName.equalsIgnoreCase(name)) {
                    return el.getTextContent().trim();
                }
            }
        }
        return "";
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
