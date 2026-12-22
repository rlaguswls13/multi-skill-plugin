package com.msp.fmt.rst;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight reStructuredText (reST) parser extracting underlined section headings
 * and {@code .. directive:: argument} blocks with options and indented bodies.
 */
public final class RstDirectiveParserLite {

    public record Section(String title, char underlineChar) {}

    public record Directive(String name, String argument, Map<String, String> options, String body) {}

    public record ParsedRst(List<Section> sections, List<Directive> directives) {}

    private static final Pattern DIRECTIVE_START = Pattern.compile("^\\.\\.\\s+([A-Za-z0-9_-]+)::\\s*(.*)$");
    private static final Pattern OPTION_LINE = Pattern.compile("^\\s+:([A-Za-z0-9_-]+):\\s*(.*)$");
    private static final Pattern UNDERLINE = Pattern.compile("^([=~\\-`'^\"#*+])\\1{2,}$");

    private RstDirectiveParserLite() {}

    public static ParsedRst parse(String rst) {
        Objects.requireNonNull(rst, "rst cannot be null");
        String[] lines = rst.replace("\r\n", "\n").split("\n", -1);
        List<Section> sections = new ArrayList<>();
        List<Directive> directives = new ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (i + 1 < lines.length && !line.isBlank() && !line.startsWith(" ")) {
                String next = lines[i + 1].trim();
                if (UNDERLINE.matcher(next).matches() && next.length() >= line.trim().length()) {
                    sections.add(new Section(line.trim(), next.charAt(0)));
                    i++;
                    continue;
                }
            }
            Matcher dm = DIRECTIVE_START.matcher(line);
            if (dm.matches()) {
                String name = dm.group(1);
                String arg = dm.group(2).trim();
                Map<String, String> opts = new LinkedHashMap<>();
                StringBuilder body = new StringBuilder();
                boolean readingOptions = true;
                int j = i + 1;
                while (j < lines.length) {
                    String sub = lines[j];
                    if (sub.isBlank()) {
                        readingOptions = false;
                        if (!body.isEmpty()) body.append('\n');
                        j++;
                        continue;
                    }
                    if (!sub.startsWith(" ") && !sub.startsWith("\t")) {
                        break;
                    }
                    if (readingOptions) {
                        Matcher om = OPTION_LINE.matcher(sub);
                        if (om.matches()) {
                            opts.put(om.group(1), om.group(2).trim());
                            j++;
                            continue;
                        }
                        readingOptions = false;
                    }
                    body.append(sub.stripLeading()).append('\n');
                    j++;
                }
                directives.add(new Directive(name, arg, Collections.unmodifiableMap(opts), body.toString().trim()));
                i = j - 1;
            }
        }
        return new ParsedRst(List.copyOf(sections), List.copyOf(directives));
    }
}
