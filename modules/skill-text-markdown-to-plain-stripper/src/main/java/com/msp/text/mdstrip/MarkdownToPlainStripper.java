package com.msp.text.mdstrip;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Strips Markdown formatting syntax (headings, bold/italic, code fences, links, images,
 * blockquotes, list markers) into clean plain text suitable for full-text search indexing.
 */
public final class MarkdownToPlainStripper {

    private static final Pattern FENCED_CODE = Pattern.compile("(?m)^```[^\\n]*$");
    private static final Pattern IMAGE = Pattern.compile("!\\[([^\\]]*)]\\([^)]*\\)");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\([^)]*\\)");
    private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6}\\s+");
    private static final Pattern BLOCKQUOTE = Pattern.compile("(?m)^>\\s?");
    private static final Pattern LIST_BULLET = Pattern.compile("(?m)^\\s*(?:[-*+]|\\d+\\.)\\s+");
    private static final Pattern INLINE_STYLE = Pattern.compile("(\\*\\*|__|~~|\\*|_|`)");
    private static final Pattern MULTI_NEWLINE = Pattern.compile("\\n{3,}");

    private MarkdownToPlainStripper() {}

    public static String strip(String markdown) {
        Objects.requireNonNull(markdown, "markdown cannot be null");
        String s = markdown.replace("\r\n", "\n");
        s = FENCED_CODE.matcher(s).replaceAll("");
        s = IMAGE.matcher(s).replaceAll("$1");
        s = LINK.matcher(s).replaceAll("$1");
        s = HEADING.matcher(s).replaceAll("");
        s = BLOCKQUOTE.matcher(s).replaceAll("");
        s = LIST_BULLET.matcher(s).replaceAll("");
        s = INLINE_STYLE.matcher(s).replaceAll("");
        s = MULTI_NEWLINE.matcher(s).replaceAll("\n\n");
        return s.trim();
    }
}
