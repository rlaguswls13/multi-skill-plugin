package com.msp.fmt.asciidoc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight AsciiDoc parser extracting document title ({@code = Title}), header attributes
 * ({@code :key: value}), section table-of-contents entries ({@code ==}, {@code ===}), and fenced source blocks.
 */
public final class AsciiDocHeaderTocParser {

    public record Section(int level, String title) {}

    public record CodeBlock(String language, String content) {}

    public record ParsedAsciiDoc(
            String title,
            Map<String, String> attributes,
            List<Section> sections,
            List<CodeBlock> codeBlocks) {}

    private static final Pattern ATTR_PATTERN = Pattern.compile("^:([A-Za-z0-9_-]+):\\s*(.*)$");
    private static final Pattern SECTION_PATTERN = Pattern.compile("^(={1,6})\\s+(.+)$");
    private static final Pattern SOURCE_HEADER = Pattern.compile("^\\[source(?:,\\s*([^\\]]+))?]$");

    private AsciiDocHeaderTocParser() {}

    public static ParsedAsciiDoc parse(String adoc) {
        Objects.requireNonNull(adoc, "adoc cannot be null");
        String title = null;
        Map<String, String> attrs = new LinkedHashMap<>();
        List<Section> sections = new ArrayList<>();
        List<CodeBlock> codeBlocks = new ArrayList<>();

        String[] lines = adoc.replace("\r\n", "\n").split("\n", -1);
        boolean inCode = false;
        String pendingLang = null;
        String activeLang = "";
        StringBuilder codeBuf = new StringBuilder();

        for (String line : lines) {
            if (inCode) {
                if ("----".equals(line.trim())) {
                    codeBlocks.add(new CodeBlock(activeLang, codeBuf.toString().stripTrailing()));
                    codeBuf.setLength(0);
                    inCode = false;
                } else {
                    codeBuf.append(line).append('\n');
                }
                continue;
            }
            String trimmed = line.trim();
            if ("----".equals(trimmed)) {
                inCode = true;
                activeLang = pendingLang == null ? "" : pendingLang;
                pendingLang = null;
                continue;
            }
            Matcher srcM = SOURCE_HEADER.matcher(trimmed);
            if (srcM.matches()) {
                pendingLang = srcM.group(1) == null ? "" : srcM.group(1).trim();
                continue;
            }
            pendingLang = null;

            Matcher attrM = ATTR_PATTERN.matcher(trimmed);
            if (attrM.matches()) {
                attrs.put(attrM.group(1), attrM.group(2).trim());
                continue;
            }
            Matcher secM = SECTION_PATTERN.matcher(trimmed);
            if (secM.matches()) {
                int level = secM.group(1).length();
                String text = secM.group(2).trim();
                if (level == 1 && title == null) {
                    title = text;
                } else {
                    sections.add(new Section(level, text));
                }
            }
        }
        return new ParsedAsciiDoc(title, Collections.unmodifiableMap(attrs), List.copyOf(sections), List.copyOf(codeBlocks));
    }
}
