package com.msp.dsl.icuformat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 ICU-style i18n message formatter supporting named interpolation ({@code {name}}),
 * {@code plural} ({@code =0}, {@code one}, {@code other}, {@code #}), and {@code select} branches.
 */
public final class IcuMessageFormatterLite {

    private IcuMessageFormatterLite() {}

    public static String format(String pattern, Map<String, Object> args) {
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(args, "args");
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < pattern.length()) {
            char c = pattern.charAt(i);
            if (c == '{') {
                int end = findMatchingBrace(pattern, i);
                if (end < 0) throw new IllegalArgumentException("Unclosed '{' at index " + i);
                String block = pattern.substring(i + 1, end);
                out.append(evalBlock(block, args));
                i = end + 1;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static String evalBlock(String block, Map<String, Object> args) {
        int comma1 = block.indexOf(',');
        if (comma1 < 0) {
            String key = block.trim();
            Object val = args.get(key);
            return val == null ? "" : String.valueOf(val);
        }
        String key = block.substring(0, comma1).trim();
        int comma2 = block.indexOf(',', comma1 + 1);
        if (comma2 < 0) throw new IllegalArgumentException("Malformed ICU block: " + block);
        String type = block.substring(comma1 + 1, comma2).trim().toLowerCase();
        String casesStr = block.substring(comma2 + 1).trim();
        Map<String, String> branches = parseBranches(casesStr);

        Object rawVal = args.get(key);
        if (type.equals("plural")) {
            long count = rawVal instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(rawVal));
            String chosen = branches.get("=" + count);
            if (chosen == null && count == 1) chosen = branches.get("one");
            if (chosen == null && count == 0) chosen = branches.get("zero");
            if (chosen == null) chosen = branches.getOrDefault("other", "");
            return format(chosen.replace("#", Long.toString(count)), args);
        } else if (type.equals("select")) {
            String s = rawVal == null ? "other" : String.valueOf(rawVal);
            String chosen = branches.getOrDefault(s, branches.getOrDefault("other", ""));
            return format(chosen, args);
        }
        throw new IllegalArgumentException("Unsupported ICU type: " + type);
    }

    private static Map<String, String> parseBranches(String s) {
        Map<String, String> map = new LinkedHashMap<>();
        int i = 0;
        while (i < s.length()) {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
            if (i >= s.length()) break;
            int open = s.indexOf('{', i);
            if (open < 0) break;
            String selector = s.substring(i, open).trim();
            int close = findMatchingBrace(s, open);
            if (close < 0) throw new IllegalArgumentException("Unclosed branch '{' for selector " + selector);
            map.put(selector, s.substring(open + 1, close));
            i = close + 1;
        }
        return map;
    }

    private static int findMatchingBrace(String s, int openIdx) {
        int depth = 0;
        for (int i = openIdx; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }
}
