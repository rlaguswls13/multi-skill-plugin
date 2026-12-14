package com.msp.sql.urlparser;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Parses standard JDBC connection URLs ({@code jdbc:postgresql://...}, {@code jdbc:mysql://...},
 * {@code jdbc:mariadb://...}, {@code jdbc:h2:...}, {@code jdbc:sqlite:...}) into structured components.
 */
public final class JdbcUrlParser {

    public record ParsedJdbcUrl(
            String vendor,
            String host,
            int port,
            String database,
            Map<String, String> parameters) {
        public ParsedJdbcUrl {
            parameters = Map.copyOf(parameters);
        }
    }

    private JdbcUrlParser() {}

    public static ParsedJdbcUrl parse(String jdbcUrl) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        if (!jdbcUrl.startsWith("jdbc:")) {
            throw new IllegalArgumentException("URL must start with 'jdbc:': " + jdbcUrl);
        }
        String rest = jdbcUrl.substring(5);
        int colon = rest.indexOf(':');
        if (colon <= 0) {
            throw new IllegalArgumentException("Missing JDBC vendor subprotocol: " + jdbcUrl);
        }
        String vendor = rest.substring(0, colon).toLowerCase();
        String remainder = rest.substring(colon + 1);

        Map<String, String> params = new LinkedHashMap<>();
        int qIdx = remainder.indexOf('?');
        if (qIdx >= 0) {
            String query = remainder.substring(qIdx + 1);
            remainder = remainder.substring(0, qIdx);
            for (String pair : query.split("&")) {
                if (pair.isEmpty()) continue;
                int eq = pair.indexOf('=');
                if (eq > 0) params.put(pair.substring(0, eq), pair.substring(eq + 1));
                else params.put(pair, "");
            }
        }

        if (remainder.startsWith("//")) {
            String authorityAndPath = remainder.substring(2);
            int slash = authorityAndPath.indexOf('/');
            String authority = slash >= 0 ? authorityAndPath.substring(0, slash) : authorityAndPath;
            String db = slash >= 0 ? authorityAndPath.substring(slash + 1) : "";
            String host = authority;
            int port = defaultPort(vendor);
            int portColon = authority.lastIndexOf(':');
            if (portColon > 0 && !authority.endsWith("]")) {
                host = authority.substring(0, portColon);
                port = Integer.parseInt(authority.substring(portColon + 1));
            }
            return new ParsedJdbcUrl(vendor, host, port, db, params);
        }

        // Embedded URLs like jdbc:h2:mem:testdb;MODE=PostgreSQL or jdbc:sqlite:/tmp/a.db
        if (remainder.contains(";")) {
            String[] segs = remainder.split(";");
            String db = segs[0];
            for (int i = 1; i < segs.length; i++) {
                int eq = segs[i].indexOf('=');
                if (eq > 0) params.put(segs[i].substring(0, eq), segs[i].substring(eq + 1));
            }
            return new ParsedJdbcUrl(vendor, "", -1, db, params);
        }
        return new ParsedJdbcUrl(vendor, "", -1, remainder, params);
    }

    private static int defaultPort(String vendor) {
        return switch (vendor) {
            case "postgresql" -> 5432;
            case "mysql", "mariadb" -> 3306;
            case "sqlserver" -> 1433;
            case "oracle" -> 1521;
            default -> -1;
        };
    }
}
