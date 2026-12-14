package com.msp.dsl.ebnf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * EBNF grammar structural validator checking rule syntax, undefined non-terminals, unreachable rules, and direct left recursion (Pure Java 21).
 */
public final class EbnfGrammarValidator {

    public record ValidationReport(boolean valid, Set<String> definedRules, Set<String> undefinedSymbols,
                                   Set<String> unreachableRules, Set<String> leftRecursiveRules, List<String> syntaxErrors) {
    }

    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_-]*");

    private EbnfGrammarValidator() {
    }

    public static ValidationReport validate(String ebnfSource) {
        Objects.requireNonNull(ebnfSource, "ebnfSource");
        Map<String, String> rules = new LinkedHashMap<>();
        List<String> syntaxErrors = new ArrayList<>();

        String cleaned = stripComments(ebnfSource);
        for (String stmt : cleaned.split(";")) {
            String trimmed = stmt.trim();
            if (trimmed.isEmpty()) continue;
            int eq = trimmed.indexOf('=');
            if (eq <= 0) {
                syntaxErrors.add("Missing '=' in rule: " + trimmed);
                continue;
            }
            String lhs = trimmed.substring(0, eq).trim();
            String rhs = trimmed.substring(eq + 1).trim();
            if (!IDENT.matcher(lhs).matches()) {
                syntaxErrors.add("Invalid rule name: " + lhs);
                continue;
            }
            if (rhs.isEmpty()) {
                syntaxErrors.add("Empty RHS for rule: " + lhs);
                continue;
            }
            if (!balancedDelimiters(rhs)) {
                syntaxErrors.add("Unbalanced brackets/parens in rule: " + lhs);
            }
            rules.put(lhs, rhs);
        }

        Map<String, Set<String>> refs = new LinkedHashMap<>();
        Set<String> undefined = new LinkedHashSet<>();
        Set<String> leftRecursive = new LinkedHashSet<>();

        for (Map.Entry<String, String> e : rules.entrySet()) {
            String lhs = e.getKey();
            String rhs = e.getValue();
            String noStrings = stripQuotes(rhs);
            Set<String> referenced = new LinkedHashSet<>();
            Matcher m = IDENT.matcher(noStrings);
            while (m.find()) {
                String sym = m.group();
                referenced.add(sym);
                if (!rules.containsKey(sym)) undefined.add(sym);
            }
            refs.put(lhs, referenced);

            // Check direct left recursion across top-level alternatives
            for (String alt : noStrings.split("\\|")) {
                String first = alt.trim();
                Matcher fm = IDENT.matcher(first);
                if (fm.lookingAt() && fm.group().equals(lhs)) {
                    leftRecursive.add(lhs);
                }
            }
        }

        Set<String> unreachable = new LinkedHashSet<>(rules.keySet());
        if (!rules.isEmpty()) {
            String start = rules.keySet().iterator().next();
            Deque<String> q = new ArrayDeque<>();
            q.add(start);
            unreachable.remove(start);
            while (!q.isEmpty()) {
                String cur = q.poll();
                for (String next : refs.getOrDefault(cur, Set.of())) {
                    if (unreachable.remove(next)) q.add(next);
                }
            }
        }

        boolean ok = syntaxErrors.isEmpty() && undefined.isEmpty();
        return new ValidationReport(ok, Set.copyOf(rules.keySet()), Set.copyOf(undefined),
                Set.copyOf(unreachable), Set.copyOf(leftRecursive), List.copyOf(syntaxErrors));
    }

    private static String stripComments(String src) {
        return src.replaceAll("\\(\\*[\\s\\S]*?\\*\\)", "");
    }

    private static String stripQuotes(String s) {
        return s.replaceAll("\"[^\"]*\"", " ").replaceAll("'[^']*'", " ");
    }

    private static boolean balancedDelimiters(String s) {
        Deque<Character> st = new ArrayDeque<>();
        boolean inSingle = false, inDouble = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'' && !inDouble) { inSingle = !inSingle; continue; }
            if (c == '"' && !inSingle) { inDouble = !inDouble; continue; }
            if (inSingle || inDouble) continue;
            if (c == '(' || c == '[' || c == '{') st.push(c);
            else if (c == ')' || c == ']' || c == '}') {
                if (st.isEmpty()) return false;
                char open = st.pop();
                if ((c == ')' && open != '(') || (c == ']' && open != '[') || (c == '}' && open != '{')) return false;
            }
        }
        return !inSingle && !inDouble && st.isEmpty();
    }
}
