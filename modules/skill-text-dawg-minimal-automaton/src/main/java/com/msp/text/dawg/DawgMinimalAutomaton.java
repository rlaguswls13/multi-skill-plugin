package com.msp.text.dawg;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Builds a minimal Directed Acyclic Word Graph (DAWG / DAFSA) from a lexicon by merging
 * equivalent suffix states (Daciuk/Mihov incremental minimization algorithm).
 */
public final class DawgMinimalAutomaton {

    private static final class State {
        boolean accepting;
        final TreeMap<Character, State> edges = new TreeMap<>();

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof State other)) return false;
            if (this.accepting != other.accepting || this.edges.size() != other.edges.size()) return false;
            for (Map.Entry<Character, State> e : this.edges.entrySet()) {
                if (other.edges.get(e.getKey()) != e.getValue()) return false;
            }
            return true;
        }

        @Override
        public int hashCode() {
            int h = accepting ? 1231 : 1237;
            for (Map.Entry<Character, State> e : edges.entrySet()) {
                h = 31 * h + e.getKey();
                h = 31 * h + System.identityHashCode(e.getValue());
            }
            return h;
        }
    }

    private final State root;
    private final int stateCount;
    private final int wordCount;

    private DawgMinimalAutomaton(State root, int stateCount, int wordCount) {
        this.root = root;
        this.stateCount = stateCount;
        this.wordCount = wordCount;
    }

    public static DawgMinimalAutomaton fromWords(Collection<String> words) {
        Objects.requireNonNull(words, "words");
        List<String> sorted = new ArrayList<>(new TreeSet<>(words));
        State root = new State();
        Map<State, State> register = new HashMap<>();
        List<EdgeRef> unchecked = new ArrayList<>();
        String prev = "";

        for (String word : sorted) {
            int common = 0;
            int max = Math.min(prev.length(), word.length());
            while (common < max && prev.charAt(common) == word.charAt(common)) common++;
            minimize(unchecked, register, common);

            State current = unchecked.isEmpty() ? root : unchecked.get(unchecked.size() - 1).child;
            for (int i = common; i < word.length(); i++) {
                char c = word.charAt(i);
                State next = new State();
                current.edges.put(c, next);
                unchecked.add(new EdgeRef(current, c, next));
                current = next;
            }
            current.accepting = true;
            prev = word;
        }
        minimize(unchecked, register, 0);
        return new DawgMinimalAutomaton(root, register.size() + 1, sorted.size());
    }

    private static void minimize(List<EdgeRef> unchecked, Map<State, State> register, int downTo) {
        for (int i = unchecked.size() - 1; i >= downTo; i--) {
            EdgeRef ref = unchecked.remove(i);
            State existing = register.get(ref.child);
            if (existing != null) {
                ref.parent.edges.put(ref.ch, existing);
            } else {
                register.put(ref.child, ref.child);
            }
        }
    }

    private record EdgeRef(State parent, char ch, State child) {}

    public boolean contains(String word) {
        if (word == null) return false;
        State cur = root;
        for (int i = 0; i < word.length(); i++) {
            cur = cur.edges.get(word.charAt(i));
            if (cur == null) return false;
        }
        return cur.accepting;
    }

    public int stateCount() { return stateCount; }
    public int wordCount() { return wordCount; }
}
