package com.msp.dsl.highlighter;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java XSS-safe HTML syntax highlighter.
 * Tokenizes comments, strings, numbers, and keywords into {@code <span class="hl-*">} elements
 * while HTML-escaping all text content.
 */
public final class SyntaxHighlighterHtml {

    public static final Set<String> JAVA_KEYWORDS = Set.of(
            "public", "private", "protected", "class", "interface", "record", "enum",
            "static", "final", "void", "return", "if", "else", "for", "while", "new",
            "try", "catch", "finally", "throw", "throws", "import", "package", "var", "true", "false", "null"
    );

    private static final Pattern TOKEN = Pattern.compile(
            "(?<COMMENT>//[^\\r\\n]*|/\\*.*?\\*/)"
                    + "|(?<STRING>\"(?:\\\\.|[^\"\\\\])*\")"
                    + "|(?<NUMBER>\\b\\d+(?:\\.\\d+)?\\b)"
                    + "|(?<WORD>\\b[A-Za-z_][A-Za-z0-9_]*\\b)",
            Pattern.DOTALL
    );

    private SyntaxHighlighterHtml() {
    }

    public static String highlight(String code, Set<String> keywords) {
        if (code == null) return "";
        Set<String> kw = keywords == null ? JAVA_KEYWORDS : keywords;
        StringBuilder sb = new StringBuilder();
        Matcher m = TOKEN.matcher(code);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) {
                sb.append(escapeHtml(code.substring(last, m.start())));
            }
            if (m.group("COMMENT") != null) {
                sb.append("<span class=\"hl-comment\">").append(escapeHtml(m.group("COMMENT"))).append("</span>");
            } else if (m.group("STRING") != null) {
                sb.append("<span class=\"hl-string\">").append(escapeHtml(m.group("STRING"))).append("</span>");
            } else if (m.group("NUMBER") != null) {
                sb.append("<span class=\"hl-number\">").append(escapeHtml(m.group("NUMBER"))).append("</span>");
            } else if (m.group("WORD") != null) {
                String word = m.group("WORD");
                if (kw.contains(word)) {
                    sb.append("<span class=\"hl-keyword\">").append(escapeHtml(word)).append("</span>");
                } else {
                    sb.append(escapeHtml(word));
                }
            }
            last = m.end();
        }
        if (last < code.length()) {
            sb.append(escapeHtml(code.substring(last)));
        }
        return sb.toString();
    }

    public static String highlightJava(String code) {
        return highlight(code, JAVA_KEYWORDS);
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
