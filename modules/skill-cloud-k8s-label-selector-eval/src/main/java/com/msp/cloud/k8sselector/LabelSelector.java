package com.msp.cloud.k8sselector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Immutable Kubernetes label selector supporting both equality-based
 * ({@code env=prod}, {@code env==prod}, {@code tier!=frontend}) and set-based
 * ({@code env in (prod,stage)}, {@code app notin (legacy)}, {@code canary}, {@code !deprecated})
 * requirements composed with logical AND ({@code ,}).
 */
public final class LabelSelector {

    private static final Pattern DNS_SUBDOMAIN = Pattern.compile(
            "^[a-z0-9]([-a-z0-9]*[a-z0-9])?(\\.[a-z0-9]([-a-z0-9]*[a-z0-9])?)*$"
    );
    private static final Pattern LABEL_NAME = Pattern.compile(
            "^[A-Za-z0-9]([-A-Za-z0-9_.]*[A-Za-z0-9])?$"
    );
    private static final Pattern SET_EXPR = Pattern.compile(
            "^([^\\s()=!]+)\\s+(in|notin)\\s*\\(([^()]*)\\)$"
    );

    private static final LabelSelector EVERYTHING = new LabelSelector(List.of());

    private final List<LabelRequirement> requirements;

    private LabelSelector(List<LabelRequirement> requirements) {
        this.requirements = List.copyOf(requirements);
    }

    public static LabelSelector everything() {
        return EVERYTHING;
    }

    /**
     * Parses a Kubernetes label selector expression.
     * An empty or blank expression returns a selector that matches all label maps.
     */
    public static LabelSelector parse(String expression) {
        if (expression == null || expression.isBlank()) {
            return EVERYTHING;
        }
        List<String> clauses = splitTopLevelClauses(expression);
        List<LabelRequirement> parsed = new ArrayList<>(clauses.size());
        for (String clause : clauses) {
            parsed.add(parseClause(clause));
        }
        return new LabelSelector(parsed);
    }

    public List<LabelRequirement> requirements() {
        return requirements;
    }

    public boolean matches(Map<String, String> labels) {
        for (LabelRequirement req : requirements) {
            if (!req.matches(labels)) {
                return false;
            }
        }
        return true;
    }

    public <T> List<T> filter(Collection<T> items, Function<T, Map<String, String>> labelExtractor) {
        Objects.requireNonNull(items, "items must not be null");
        Objects.requireNonNull(labelExtractor, "labelExtractor must not be null");
        List<T> matched = new ArrayList<>();
        for (T item : items) {
            if (matches(labelExtractor.apply(item))) {
                matched.add(item);
            }
        }
        return matched;
    }

    public String toSelectorString() {
        return requirements.stream()
                .map(LabelRequirement::toSelectorString)
                .collect(Collectors.joining(","));
    }

    @Override
    public String toString() {
        return toSelectorString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LabelSelector other)) return false;
        return requirements.equals(other.requirements);
    }

    @Override
    public int hashCode() {
        return requirements.hashCode();
    }

    private static List<String> splitTopLevelClauses(String expression) {
        List<String> clauses = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;

        for (int i = 0; i < expression.length(); i++) {
            char c = expression.charAt(i);
            if (c == '(') {
                depth++;
                current.append(c);
            } else if (c == ')') {
                depth--;
                if (depth < 0) {
                    throw new IllegalArgumentException("Unbalanced ')' in label selector: " + expression);
                }
                current.append(c);
            } else if (c == ',' && depth == 0) {
                String clause = current.toString().trim();
                if (clause.isEmpty()) {
                    throw new IllegalArgumentException("Empty requirement in label selector: " + expression);
                }
                clauses.add(clause);
                current.setLength(0);
            } else {
                current.append(c);
            }
        }

        if (depth != 0) {
            throw new IllegalArgumentException("Unclosed '(' in label selector: " + expression);
        }
        String last = current.toString().trim();
        if (last.isEmpty()) {
            throw new IllegalArgumentException("Trailing comma in label selector: " + expression);
        }
        clauses.add(last);
        return clauses;
    }

    private static LabelRequirement parseClause(String clause) {
        // 1. Set-based: key in (v1, v2) or key notin (v1, v2)
        Matcher setMatcher = SET_EXPR.matcher(clause);
        if (setMatcher.matches()) {
            String key = setMatcher.group(1).trim();
            validateLabelKey(key);
            String opToken = setMatcher.group(2);
            String valuesRaw = setMatcher.group(3).trim();
            if (valuesRaw.isEmpty()) {
                throw new IllegalArgumentException("Set operator '" + opToken + "' requires at least one value in: " + clause);
            }
            Set<String> values = new LinkedHashSet<>();
            for (String token : valuesRaw.split(",")) {
                String v = token.trim();
                if (v.isEmpty()) {
                    throw new IllegalArgumentException("Empty value inside set operator in: " + clause);
                }
                validateLabelValue(v);
                values.add(v);
            }
            SelectorOperator op = "in".equals(opToken) ? SelectorOperator.IN : SelectorOperator.NOT_IN;
            return new LabelRequirement(key, op, values);
        }

        // 2. Inequality: key != value
        int neqIdx = clause.indexOf("!=");
        if (neqIdx != -1) {
            String key = clause.substring(0, neqIdx).trim();
            String value = clause.substring(neqIdx + 2).trim();
            validateLabelKey(key);
            validateLabelValue(value);
            return new LabelRequirement(key, SelectorOperator.NOT_EQUALS, Set.of(value));
        }

        // 3. Equality: key == value or key = value
        int eqIdx = clause.indexOf('=');
        if (eqIdx != -1) {
            String key = clause.substring(0, eqIdx).trim();
            String value = (eqIdx + 1 < clause.length() && clause.charAt(eqIdx + 1) == '=')
                    ? clause.substring(eqIdx + 2).trim()
                    : clause.substring(eqIdx + 1).trim();
            validateLabelKey(key);
            validateLabelValue(value);
            return new LabelRequirement(key, SelectorOperator.EQUALS, Set.of(value));
        }

        // 4. Does not exist: !key
        if (clause.startsWith("!")) {
            String key = clause.substring(1).trim();
            validateLabelKey(key);
            return new LabelRequirement(key, SelectorOperator.DOES_NOT_EXIST, Set.of());
        }

        // 5. Exists: key
        validateLabelKey(clause);
        return new LabelRequirement(clause, SelectorOperator.EXISTS, Set.of());
    }

    static void validateLabelKey(String key) {
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("Label key must not be empty");
        }
        int slashIdx = key.indexOf('/');
        String namePart;
        if (slashIdx != -1) {
            if (key.indexOf('/', slashIdx + 1) != -1) {
                throw new IllegalArgumentException("Label key must contain at most one '/': " + key);
            }
            String prefix = key.substring(0, slashIdx);
            namePart = key.substring(slashIdx + 1);
            if (prefix.isEmpty() || prefix.length() > 253 || !DNS_SUBDOMAIN.matcher(prefix).matches()) {
                throw new IllegalArgumentException("Invalid label key prefix: " + key);
            }
        } else {
            namePart = key;
        }
        if (namePart.isEmpty() || namePart.length() > 63 || !LABEL_NAME.matcher(namePart).matches()) {
            throw new IllegalArgumentException("Invalid label key name: " + key);
        }
    }

    static void validateLabelValue(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Label value must not be null");
        }
        if (value.isEmpty()) {
            return;
        }
        if (value.length() > 63 || !LABEL_NAME.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid label value: '" + value + "'");
        }
    }
}
