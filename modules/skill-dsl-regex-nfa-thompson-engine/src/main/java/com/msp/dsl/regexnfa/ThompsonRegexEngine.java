package com.msp.dsl.regexnfa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * ReDoS-proof O(N*M) Thompson NFA regular expression engine supporting literals, '.', '|', '*', '+', '?', and grouping (Pure Java 21).
 */
public final class ThompsonRegexEngine {

    private static final int SPLIT = -1;
    private static final int ANY = -2;
    private static final int MATCH = -3;

    private static final class State {
        final int c;
        State out;
        State out1;
        int lastList = -1;

        State(int c, State out, State out1) {
            this.c = c;
            this.out = out;
            this.out1 = out1;
        }
    }

    private record Frag(State start, List<State> outList, List<Boolean> isOut1) {
        void patch(State s) {
            for (int i = 0; i < outList.size(); i++) {
                if (isOut1.get(i)) outList.get(i).out1 = s;
                else outList.get(i).out = s;
            }
        }
    }

    private final State startState;

    private ThompsonRegexEngine(State startState) {
        this.startState = startState;
    }

    public static ThompsonRegexEngine compile(String pattern) {
        Objects.requireNonNull(pattern, "pattern");
        List<Integer> postfix = toPostfix(pattern);
        if (postfix.isEmpty()) {
            return new ThompsonRegexEngine(new State(MATCH, null, null));
        }
        Deque<Frag> stack = new ArrayDeque<>();
        for (int tok : postfix) {
            switch (tok) {
                case -10 -> { // CONCAT
                    Frag e2 = stack.pop();
                    Frag e1 = stack.pop();
                    e1.patch(e2.start());
                    stack.push(new Frag(e1.start(), e2.outList(), e2.isOut1()));
                }
                case -11 -> { // ALT |
                    Frag e2 = stack.pop();
                    Frag e1 = stack.pop();
                    State s = new State(SPLIT, e1.start(), e2.start());
                    List<State> outs = new ArrayList<>(e1.outList());
                    outs.addAll(e2.outList());
                    List<Boolean> flags = new ArrayList<>(e1.isOut1());
                    flags.addAll(e2.isOut1());
                    stack.push(new Frag(s, outs, flags));
                }
                case -12 -> { // ZERO_OR_ONE ?
                    Frag e = stack.pop();
                    State s = new State(SPLIT, e.start(), null);
                    List<State> outs = new ArrayList<>(e.outList());
                    outs.add(s);
                    List<Boolean> flags = new ArrayList<>(e.isOut1());
                    flags.add(true);
                    stack.push(new Frag(s, outs, flags));
                }
                case -13 -> { // ZERO_OR_MORE *
                    Frag e = stack.pop();
                    State s = new State(SPLIT, e.start(), null);
                    e.patch(s);
                    stack.push(new Frag(s, List.of(s), List.of(true)));
                }
                case -14 -> { // ONE_OR_MORE +
                    Frag e = stack.pop();
                    State s = new State(SPLIT, e.start(), null);
                    e.patch(s);
                    stack.push(new Frag(e.start(), List.of(s), List.of(true)));
                }
                default -> {
                    State s = new State(tok, null, null);
                    stack.push(new Frag(s, List.of(s), List.of(false)));
                }
            }
        }
        if (stack.size() != 1) throw new IllegalArgumentException("Malformed regex: " + pattern);
        Frag f = stack.pop();
        f.patch(new State(MATCH, null, null));
        return new ThompsonRegexEngine(f.start());
    }

    public boolean matches(String input) {
        Objects.requireNonNull(input, "input");
        Set<State> current = new HashSet<>();
        addState(current, startState);
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            Set<State> next = new HashSet<>();
            for (State s : current) {
                if (s.c == ch || s.c == ANY) {
                    addState(next, s.out);
                }
            }
            current = next;
            if (current.isEmpty()) return false;
        }
        for (State s : current) {
            if (s.c == MATCH) return true;
        }
        return false;
    }

    private static void addState(Set<State> set, State s) {
        if (s == null || !set.add(s)) return;
        if (s.c == SPLIT) {
            addState(set, s.out);
            addState(set, s.out1);
        }
    }

    // Token codes: char >= 0, ANY=-2, CONCAT=-10, ALT=-11, ?=-12, *=-13, +=-14
    private static List<Integer> toPostfix(String re) {
        List<Integer> out = new ArrayList<>();
        int nalt = 0, natom = 0;
        Deque<int[]> parens = new ArrayDeque<>();
        for (int i = 0; i < re.length(); i++) {
            char c = re.charAt(i);
            switch (c) {
                case '(' -> {
                    if (natom > 1) { --natom; out.add(-10); }
                    parens.push(new int[]{nalt, natom});
                    nalt = 0; natom = 0;
                }
                case '|' -> {
                    if (natom == 0) throw new IllegalArgumentException("Empty alternative");
                    while (--natom > 0) out.add(-10);
                    nalt++;
                }
                case ')' -> {
                    if (parens.isEmpty() || natom == 0) throw new IllegalArgumentException("Unbalanced ')'");
                    while (--natom > 0) out.add(-10);
                    for (; nalt > 0; nalt--) out.add(-11);
                    int[] prev = parens.pop();
                    nalt = prev[0]; natom = prev[1] + 1;
                }
                case '*', '+', '?' -> {
                    if (natom == 0) throw new IllegalArgumentException("Quantifier without atom");
                    out.add(c == '*' ? -13 : (c == '+' ? -14 : -12));
                }
                default -> {
                    int lit;
                    if (c == '\\' && i + 1 < re.length()) lit = re.charAt(++i);
                    else if (c == '.') lit = ANY;
                    else lit = c;
                    if (natom > 1) { --natom; out.add(-10); }
                    out.add(lit);
                    natom++;
                }
            }
        }
        if (!parens.isEmpty()) throw new IllegalArgumentException("Unclosed '('");
        while (--natom > 0) out.add(-10);
        for (; nalt > 0; nalt--) out.add(-11);
        return out;
    }
}
