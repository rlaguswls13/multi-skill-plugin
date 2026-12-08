package com.msp.sql.orderbyguard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Safe dynamic SQL {@code ORDER BY} clause builder backed by an explicit column whitelist.
 *
 * <p>Prevents SQL injection in dynamic sorting APIs by mapping untrusted logical sort keys
 * strictly to pre-validated physical column identifiers (with optional table alias prefix).
 */
public final class OrderByWhitelistGuard {

    private static final Pattern SAFE_COLUMN_IDENTIFIER =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");
    private static final int DEFAULT_MAX_SORT_FIELDS = 10;

    private final Map<String, String> whitelist;
    private final List<SortSpec> defaultOrder;
    private final int maxSortFields;

    private OrderByWhitelistGuard(
            Map<String, String> whitelist,
            List<SortSpec> defaultOrder,
            int maxSortFields
    ) {
        this.whitelist = Collections.unmodifiableMap(new LinkedHashMap<>(whitelist));
        this.defaultOrder = List.copyOf(defaultOrder);
        this.maxSortFields = maxSortFields;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns {@code true} if the given logical field key is present in the whitelist.
     */
    public boolean isAllowed(String logicalField) {
        return logicalField != null && whitelist.containsKey(logicalField);
    }

    /**
     * Builds an {@code ORDER BY ...} SQL clause from the given sort specifications.
     * Returns {@code ""} if no specifications are provided and no default order is configured.
     */
    public String buildClause(SortSpec... specs) {
        if (specs == null || specs.length == 0) {
            return buildClause(List.of());
        }
        return buildClause(List.of(specs));
    }

    /**
     * Builds an {@code ORDER BY ...} SQL clause from the given sort specifications.
     *
     * @throws IllegalArgumentException if any field is not whitelisted or maxSortFields is exceeded
     */
    public String buildClause(List<SortSpec> specs) {
        List<SortSpec> effective = (specs == null || specs.isEmpty()) ? defaultOrder : specs;
        if (effective.isEmpty()) {
            return "";
        }
        if (effective.size() > maxSortFields) {
            throw new IllegalArgumentException(
                    "Too many sort fields: " + effective.size() + " (max allowed: " + maxSortFields + ")");
        }

        StringBuilder sb = new StringBuilder("ORDER BY ");
        for (int i = 0; i < effective.size(); i++) {
            SortSpec spec = Objects.requireNonNull(effective.get(i), "SortSpec must not be null");
            String physicalColumn = whitelist.get(spec.field());
            if (physicalColumn == null) {
                throw new IllegalArgumentException("Disallowed sort field: '" + spec.field() + "'");
            }
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(physicalColumn)
                    .append(' ')
                    .append(spec.direction().name())
                    .append(spec.nullsOrder().sqlSuffix());
        }
        return sb.toString();
    }

    /**
     * Parses a user-supplied comma-separated sort expression and builds a safe {@code ORDER BY} clause.
     *
     * <p>Supported token formats:
     * <ul>
     *     <li>{@code -createdAt} / {@code +name} (prefix {@code -} = DESC, {@code +} or none = ASC)</li>
     *     <li>{@code createdAt:desc} / {@code name:asc}</li>
     *     <li>{@code createdAt DESC NULLS LAST, name ASC NULLS FIRST}</li>
     * </ul>
     *
     * @throws IllegalArgumentException on any unwhitelisted field, malformed syntax, or injection attempt
     */
    public String parseAndBuild(String rawSortExpression) {
        if (rawSortExpression == null || rawSortExpression.isBlank()) {
            return buildClause(List.of());
        }

        String[] parts = rawSortExpression.split(",", -1);
        List<SortSpec> specs = new ArrayList<>(parts.length);

        for (String rawPart : parts) {
            String part = rawPart.trim();
            if (part.isEmpty()) {
                throw new IllegalArgumentException("Empty sort segment in expression: '" + rawSortExpression + "'");
            }
            specs.add(parseSingleSpec(part));
        }

        return buildClause(specs);
    }

    private SortSpec parseSingleSpec(String token) {
        // Case 1: colon syntax "field:asc" or "field:desc"
        if (token.contains(":")) {
            String[] kv = token.split(":", -1);
            if (kv.length != 2 || kv[0].isBlank() || kv[1].isBlank()) {
                throw new IllegalArgumentException("Invalid colon sort token: '" + token + "'");
            }
            String field = kv[0].trim();
            SortDirection dir = parseDirection(kv[1].trim(), token);
            return new SortSpec(field, dir, NullsOrder.DEFAULT);
        }

        // Case 2: whitespace-separated SQL-like syntax "field [ASC|DESC] [NULLS FIRST|LAST]"
        String[] words = token.split("\\s+");
        String rawField = words[0];
        SortDirection direction = SortDirection.ASC;
        NullsOrder nullsOrder = NullsOrder.DEFAULT;

        if (rawField.startsWith("-")) {
            if (words.length > 1) {
                throw new IllegalArgumentException("Cannot mix '-' prefix with explicit modifiers: '" + token + "'");
            }
            return new SortSpec(rawField.substring(1), SortDirection.DESC, NullsOrder.DEFAULT);
        }
        if (rawField.startsWith("+")) {
            if (words.length > 1) {
                throw new IllegalArgumentException("Cannot mix '+' prefix with explicit modifiers: '" + token + "'");
            }
            return new SortSpec(rawField.substring(1), SortDirection.ASC, NullsOrder.DEFAULT);
        }

        int idx = 1;
        if (idx < words.length && ("ASC".equalsIgnoreCase(words[idx]) || "DESC".equalsIgnoreCase(words[idx]))) {
            direction = parseDirection(words[idx], token);
            idx++;
        }

        if (idx < words.length) {
            if (idx + 1 < words.length && "NULLS".equalsIgnoreCase(words[idx])) {
                String placement = words[idx + 1].toUpperCase(Locale.ROOT);
                if ("FIRST".equals(placement)) {
                    nullsOrder = NullsOrder.NULLS_FIRST;
                } else if ("LAST".equals(placement)) {
                    nullsOrder = NullsOrder.NULLS_LAST;
                } else {
                    throw new IllegalArgumentException("Invalid NULLS placement in sort token: '" + token + "'");
                }
                idx += 2;
            }
        }

        if (idx != words.length) {
            throw new IllegalArgumentException("Unexpected trailing tokens in sort expression: '" + token + "'");
        }

        return new SortSpec(rawField, direction, nullsOrder);
    }

    private static SortDirection parseDirection(String rawDir, String fullToken) {
        String upper = rawDir.toUpperCase(Locale.ROOT);
        if ("ASC".equals(upper)) {
            return SortDirection.ASC;
        }
        if ("DESC".equals(upper)) {
            return SortDirection.DESC;
        }
        throw new IllegalArgumentException("Invalid sort direction '" + rawDir + "' in token: '" + fullToken + "'");
    }

    public static final class Builder {
        private final Map<String, String> whitelist = new LinkedHashMap<>();
        private final List<SortSpec> defaultOrder = new ArrayList<>();
        private int maxSortFields = DEFAULT_MAX_SORT_FIELDS;

        private Builder() {
        }

        /**
         * Allows a physical column (e.g. {@code "created_at"} or {@code "u.created_at"}) under the same logical key.
         */
        public Builder allow(String column) {
            return allow(column, column);
        }

        /**
         * Maps a logical API sort key (e.g. {@code "createdAt"}) to a validated physical column (e.g. {@code "u.created_at"}).
         */
        public Builder allow(String logicalKey, String physicalColumn) {
            if (logicalKey == null || logicalKey.isBlank()) {
                throw new IllegalArgumentException("logicalKey must not be null or blank");
            }
            if (physicalColumn == null || !SAFE_COLUMN_IDENTIFIER.matcher(physicalColumn).matches()) {
                throw new IllegalArgumentException("Invalid physical column identifier: '" + physicalColumn + "'");
            }
            whitelist.put(logicalKey, physicalColumn);
            return this;
        }

        /**
         * Allows all given column names as both logical keys and physical columns.
         */
        public Builder allowAll(Collection<String> columns) {
            Objects.requireNonNull(columns, "columns must not be null");
            for (String col : columns) {
                allow(col);
            }
            return this;
        }

        /**
         * Sets default fallback sort specifications used when caller provides no sort fields.
         */
        public Builder defaultOrder(SortSpec... specs) {
            Objects.requireNonNull(specs, "specs must not be null");
            this.defaultOrder.clear();
            Collections.addAll(this.defaultOrder, specs);
            return this;
        }

        /**
         * Limits the maximum number of sort fields permitted in a single {@code ORDER BY} clause.
         */
        public Builder maxSortFields(int maxSortFields) {
            if (maxSortFields < 1) {
                throw new IllegalArgumentException("maxSortFields must be >= 1");
            }
            this.maxSortFields = maxSortFields;
            return this;
        }

        public OrderByWhitelistGuard build() {
            if (whitelist.isEmpty()) {
                throw new IllegalStateException("Whitelist must contain at least one allowed column");
            }
            for (SortSpec spec : defaultOrder) {
                if (!whitelist.containsKey(spec.field())) {
                    throw new IllegalStateException("Default sort field is not whitelisted: " + spec.field());
                }
            }
            return new OrderByWhitelistGuard(whitelist, defaultOrder, maxSortFields);
        }
    }
}
