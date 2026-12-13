package com.msp.dsl.mjml;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java 21 lightweight MJML-to-HTML responsive email compiler.
 * <p>
 * Supports {@code <mjml>}, {@code <mj-head>} ({@code <mj-title>}, {@code <mj-preview>}),
 * {@code <mj-body>}, {@code <mj-section>}, {@code <mj-column>}, {@code <mj-text>},
 * {@code <mj-button>}, {@code <mj-image>}, and {@code <mj-divider>}.
 */
public final class MjmlCompiler {

    public MjmlCompiler() {
    }

    /**
     * Compiles MJML markup into a responsive inline-styled HTML email document plus any warnings.
     */
    public MjmlCompileResult compile(String mjml) {
        if (mjml == null || mjml.isBlank()) {
            throw new MjmlException("MJML input must not be null or blank");
        }
        Document doc = parseXmlSecurely(mjml);
        Element root = doc.getDocumentElement();
        if (!"mjml".equals(root.getTagName())) {
            throw new MjmlException("Root element must be <mjml> but found <" + root.getTagName() + ">");
        }

        List<String> warnings = new ArrayList<>();
        String title = "";
        String preview = "";
        Element bodyEl = null;

        for (Element child : childElements(root)) {
            switch (child.getTagName()) {
                case "mj-head" -> {
                    for (Element headChild : childElements(child)) {
                        switch (headChild.getTagName()) {
                            case "mj-title" -> title = headChild.getTextContent().trim();
                            case "mj-preview" -> preview = headChild.getTextContent().trim();
                            default -> warnings.add("Unsupported <mj-head> child ignored: <" + headChild.getTagName() + ">");
                        }
                    }
                }
                case "mj-body" -> bodyEl = child;
                default -> warnings.add("Unsupported <mjml> child ignored: <" + child.getTagName() + ">");
            }
        }

        if (bodyEl == null) {
            throw new MjmlException("Missing required <mj-body> element inside <mjml>");
        }

        String bodyBg = sanitizeCss(attr(bodyEl, "background-color", "#ffffff"));
        String bodyWidth = sanitizeCss(attr(bodyEl, "width", "600px"));

        StringBuilder html = new StringBuilder(1024);
        html.append("<!doctype html>\n");
        html.append("<html lang=\"en\">\n<head>\n");
        html.append("  <meta charset=\"UTF-8\">\n");
        html.append("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n");
        if (!title.isEmpty()) {
            html.append("  <title>").append(escapeHtml(title)).append("</title>\n");
        }
        html.append("  <style>\n");
        html.append("    body { margin: 0; padding: 0; -webkit-text-size-adjust: 100%; }\n");
        html.append("    table, td { border-collapse: collapse; }\n");
        html.append("    img { border: 0; height: auto; line-height: 100%; outline: none; text-decoration: none; }\n");
        html.append("    @media only screen and (max-width:480px) { .mj-column { width: 100% !important; display: block !important; } }\n");
        html.append("  </style>\n");
        html.append("</head>\n");
        html.append("<body style=\"margin:0;padding:0;background-color:").append(bodyBg).append(";\">\n");

        if (!preview.isEmpty()) {
            html.append("  <div style=\"display:none;font-size:1px;color:#ffffff;line-height:1px;max-height:0px;max-width:0px;opacity:0;overflow:hidden;\">")
                    .append(escapeHtml(preview))
                    .append("</div>\n");
        }

        html.append("  <div style=\"background-color:").append(bodyBg).append(";\">\n");
        for (Element child : childElements(bodyEl)) {
            if ("mj-section".equals(child.getTagName())) {
                renderSection(child, bodyWidth, html, warnings);
            } else {
                warnings.add("Unsupported <mj-body> child ignored: <" + child.getTagName() + ">");
            }
        }
        html.append("  </div>\n");
        html.append("</body>\n</html>");

        return new MjmlCompileResult(html.toString(), warnings);
    }

    /**
     * Compiles MJML markup and returns the HTML string directly.
     */
    public String compileToHtml(String mjml) {
        return compile(mjml).html();
    }

    /**
     * Static convenience helper.
     */
    public static String compileDefault(String mjml) {
        return new MjmlCompiler().compileToHtml(mjml);
    }

    private void renderSection(Element section, String maxWidth, StringBuilder html, List<String> warnings) {
        String bg = sanitizeCss(attr(section, "background-color", "transparent"));
        String padding = sanitizeCss(attr(section, "padding", "20px 0"));

        List<Element> columns = new ArrayList<>();
        for (Element child : childElements(section)) {
            if ("mj-column".equals(child.getTagName())) {
                columns.add(child);
            } else {
                warnings.add("Unsupported <mj-section> child ignored: <" + child.getTagName() + ">");
            }
        }

        html.append("    <div style=\"margin:0 auto;max-width:").append(maxWidth)
                .append(";background-color:").append(bg).append(";\">\n");
        html.append("      <table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"width:100%;background-color:")
                .append(bg).append(";\">\n");
        html.append("        <tr>\n");
        html.append("          <td style=\"padding:").append(padding).append(";text-align:center;vertical-align:top;font-size:0;\">\n");

        int colCount = Math.max(1, columns.size());
        String defaultColWidth = formatColumnPercent(colCount);

        for (Element col : columns) {
            renderColumn(col, defaultColWidth, html, warnings);
        }

        html.append("          </td>\n");
        html.append("        </tr>\n");
        html.append("      </table>\n");
        html.append("    </div>\n");
    }

    private void renderColumn(Element col, String defaultWidth, StringBuilder html, List<String> warnings) {
        String width = sanitizeCss(attr(col, "width", defaultWidth));
        String bg = sanitizeCss(attr(col, "background-color", "transparent"));
        String padding = sanitizeCss(attr(col, "padding", "0"));

        html.append("            <div class=\"mj-column\" style=\"display:inline-block;vertical-align:top;width:")
                .append(width).append(";background-color:").append(bg).append(";padding:").append(padding).append(";\">\n");
        html.append("              <table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" width=\"100%\">\n");

        for (Element child : childElements(col)) {
            switch (child.getTagName()) {
                case "mj-text" -> renderText(child, html);
                case "mj-button" -> renderButton(child, html);
                case "mj-image" -> renderImage(child, html);
                case "mj-divider" -> renderDivider(child, html);
                default -> warnings.add("Unsupported <mj-column> child ignored: <" + child.getTagName() + ">");
            }
        }

        html.append("              </table>\n");
        html.append("            </div>\n");
    }

    private void renderText(Element el, StringBuilder html) {
        String color = sanitizeCss(attr(el, "color", "#333333"));
        String fontSize = sanitizeCss(attr(el, "font-size", "14px"));
        String fontFamily = sanitizeCss(attr(el, "font-family", "Arial, Helvetica, sans-serif"));
        String fontWeight = sanitizeCss(attr(el, "font-weight", "normal"));
        String align = sanitizeCss(attr(el, "align", "left"));
        String padding = sanitizeCss(attr(el, "padding", "10px 25px"));
        String lineHeight = sanitizeCss(attr(el, "line-height", "1.5"));

        html.append("                <tr><td align=\"").append(escapeHtml(align))
                .append("\" style=\"padding:").append(padding)
                .append(";font-family:").append(fontFamily)
                .append(";font-size:").append(fontSize)
                .append(";font-weight:").append(fontWeight)
                .append(";line-height:").append(lineHeight)
                .append(";color:").append(color)
                .append(";text-align:").append(align).append(";\">")
                .append(escapeHtml(el.getTextContent().trim()))
                .append("</td></tr>\n");
    }

    private void renderButton(Element el, StringBuilder html) {
        String href = validateUrl(attr(el, "href", "#"), "mj-button/@href");
        String bg = sanitizeCss(attr(el, "background-color", "#2563eb"));
        String color = sanitizeCss(attr(el, "color", "#ffffff"));
        String borderRadius = sanitizeCss(attr(el, "border-radius", "4px"));
        String fontSize = sanitizeCss(attr(el, "font-size", "14px"));
        String fontFamily = sanitizeCss(attr(el, "font-family", "Arial, Helvetica, sans-serif"));
        String align = sanitizeCss(attr(el, "align", "center"));
        String padding = sanitizeCss(attr(el, "padding", "10px 25px"));
        String innerPadding = sanitizeCss(attr(el, "inner-padding", "10px 24px"));

        html.append("                <tr><td align=\"").append(escapeHtml(align))
                .append("\" style=\"padding:").append(padding).append(";\">\n");
        html.append("                  <table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"border-collapse:separate;\">\n");
        html.append("                    <tr><td align=\"center\" bgcolor=\"").append(escapeHtml(bg))
                .append("\" style=\"background-color:").append(bg)
                .append(";border-radius:").append(borderRadius).append(";\">\n");
        html.append("                      <a href=\"").append(escapeHtml(href))
                .append("\" target=\"_blank\" style=\"display:inline-block;padding:").append(innerPadding)
                .append(";font-family:").append(fontFamily)
                .append(";font-size:").append(fontSize)
                .append(";font-weight:bold;color:").append(color)
                .append(";text-decoration:none;border-radius:").append(borderRadius).append(";\">")
                .append(escapeHtml(el.getTextContent().trim()))
                .append("</a>\n");
        html.append("                    </td></tr>\n");
        html.append("                  </table>\n");
        html.append("                </td></tr>\n");
    }

    private void renderImage(Element el, StringBuilder html) {
        String src = validateUrl(attr(el, "src", ""), "mj-image/@src");
        if (src.isEmpty()) {
            throw new MjmlException("<mj-image> requires a non-empty src attribute");
        }
        String alt = attr(el, "alt", "");
        String width = sanitizeCss(attr(el, "width", "100%"));
        String align = sanitizeCss(attr(el, "align", "center"));
        String padding = sanitizeCss(attr(el, "padding", "10px 25px"));
        String href = attr(el, "href", "");

        html.append("                <tr><td align=\"").append(escapeHtml(align))
                .append("\" style=\"padding:").append(padding).append(";\">");
        if (!href.isEmpty()) {
            String safeHref = validateUrl(href, "mj-image/@href");
            html.append("<a href=\"").append(escapeHtml(safeHref)).append("\" target=\"_blank\">");
        }
        html.append("<img src=\"").append(escapeHtml(src))
                .append("\" alt=\"").append(escapeHtml(alt))
                .append("\" style=\"display:block;border:0;outline:none;text-decoration:none;height:auto;width:")
                .append(width).append(";max-width:100%;\" />");
        if (!href.isEmpty()) {
            html.append("</a>");
        }
        html.append("</td></tr>\n");
    }

    private void renderDivider(Element el, StringBuilder html) {
        String borderColor = sanitizeCss(attr(el, "border-color", "#e5e7eb"));
        String borderWidth = sanitizeCss(attr(el, "border-width", "1px"));
        String borderStyle = sanitizeCss(attr(el, "border-style", "solid"));
        String padding = sanitizeCss(attr(el, "padding", "10px 25px"));

        html.append("                <tr><td style=\"padding:").append(padding).append(";\">")
                .append("<p style=\"border-top:").append(borderWidth).append(' ').append(borderStyle).append(' ').append(borderColor)
                .append(";font-size:1px;margin:0 auto;width:100%;\"></p>")
                .append("</td></tr>\n");
    }

    private static Document parseXmlSecurely(String xml) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            dbf.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);
            DocumentBuilder builder = dbf.newDocumentBuilder();
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new MjmlException("Failed to parse MJML XML: " + e.getMessage(), e);
        }
    }

    private static List<Element> childElements(Element parent) {
        List<Element> result = new ArrayList<>();
        NodeList list = parent.getChildNodes();
        for (int i = 0; i < list.getLength(); i++) {
            Node n = list.item(i);
            if (n instanceof Element el) {
                result.add(el);
            }
        }
        return result;
    }

    private static String attr(Element el, String name, String defaultValue) {
        if (!el.hasAttribute(name)) {
            return defaultValue;
        }
        String val = el.getAttribute(name).trim();
        return val.isEmpty() ? defaultValue : val;
    }

    private static String formatColumnPercent(int count) {
        if (count == 1) return "100%";
        if (count == 2) return "50%";
        if (count == 4) return "25%";
        return String.format(Locale.ROOT, "%.2f%%", 100.0 / count);
    }

    private static String validateUrl(String url, String attrContext) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || lower.startsWith("mailto:") || lower.startsWith("#") || lower.startsWith("/")) {
            return trimmed;
        }
        throw new MjmlException("Unsafe URL scheme rejected in " + attrContext + ": " + trimmed);
    }

    private static String sanitizeCss(String raw) {
        if (raw == null) return "";
        String lower = raw.toLowerCase(Locale.ROOT);
        if (raw.contains(";") || raw.contains("<") || raw.contains(">") || raw.contains("\"")
                || lower.contains("javascript:") || lower.contains("expression(")) {
            throw new MjmlException("Unsafe CSS attribute value rejected: " + raw);
        }
        return raw;
    }

    private static String escapeHtml(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
