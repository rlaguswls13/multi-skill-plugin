package com.msp.cloud.tenantcontext;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Multi-tenant context resolver extracting tenant ID from HTTP header, Host subdomain,
 * or JWT payload claim with strict allowlist/regex sanitization and AutoCloseable ThreadLocal scope (Pure Java 21).
 */
public final class TenantContextResolver {

    public enum Source {
        HEADER, SUBDOMAIN, JWT_CLAIM
    }

    public record ResolutionResult(String tenantId, Source source) {
    }

    public record RequestInput(Map<String, String> headers, String host, String authorizationHeader) {
        public static RequestInput of(Map<String, String> headers, String host, String auth) {
            return new RequestInput(headers == null ? Map.of() : headers, host, auth);
        }
    }

    public static final class TenantContext {
        private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

        private TenantContext() {
        }

        public static Optional<String> current() {
            return Optional.ofNullable(CURRENT.get());
        }

        public static Scope open(String tenantId) {
            Objects.requireNonNull(tenantId, "tenantId");
            String previous = CURRENT.get();
            CURRENT.set(tenantId);
            return () -> {
                if (previous == null) {
                    CURRENT.remove();
                } else {
                    CURRENT.set(previous);
                }
            };
        }

        public interface Scope extends AutoCloseable {
            @Override
            void close();
        }
    }

    private final List<Source> priorityOrder;
    private final String headerName;
    private final String baseDomain;
    private final String jwtClaimName;
    private final Pattern tenantIdPattern;

    private TenantContextResolver(List<Source> priorityOrder, String headerName,
                                  String baseDomain, String jwtClaimName, Pattern tenantIdPattern) {
        this.priorityOrder = List.copyOf(priorityOrder);
        this.headerName = headerName;
        this.baseDomain = baseDomain == null ? null : baseDomain.toLowerCase(Locale.ROOT);
        this.jwtClaimName = jwtClaimName;
        this.tenantIdPattern = tenantIdPattern;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Optional<ResolutionResult> resolve(RequestInput input) {
        Objects.requireNonNull(input, "input");
        for (Source source : priorityOrder) {
            Optional<String> candidate = switch (source) {
                case HEADER -> extractHeader(input.headers());
                case SUBDOMAIN -> extractSubdomain(input.host());
                case JWT_CLAIM -> extractJwtClaim(input.authorizationHeader());
            };
            if (candidate.isPresent()) {
                String value = candidate.get().trim();
                if (!tenantIdPattern.matcher(value).matches()) {
                    throw new IllegalArgumentException("Invalid tenant ID format from " + source + ": " + value);
                }
                return Optional.of(new ResolutionResult(value, source));
            }
        }
        return Optional.empty();
    }

    private Optional<String> extractHeader(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) return Optional.empty();
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(headerName)
                    && e.getValue() != null && !e.getValue().isBlank()) {
                return Optional.of(e.getValue());
            }
        }
        return Optional.empty();
    }

    private Optional<String> extractSubdomain(String host) {
        if (host == null || host.isBlank() || baseDomain == null || baseDomain.isBlank()) {
            return Optional.empty();
        }
        String cleanHost = host.trim().toLowerCase(Locale.ROOT);
        int colon = cleanHost.indexOf(':');
        if (colon > 0) {
            cleanHost = cleanHost.substring(0, colon);
        }
        String suffix = "." + baseDomain;
        if (!cleanHost.endsWith(suffix) || cleanHost.length() <= suffix.length()) {
            return Optional.empty();
        }
        String sub = cleanHost.substring(0, cleanHost.length() - suffix.length());
        int lastDot = sub.lastIndexOf('.');
        String leaf = lastDot >= 0 ? sub.substring(lastDot + 1) : sub;
        return leaf.isBlank() || leaf.equals("www") ? Optional.empty() : Optional.of(leaf);
    }

    private Optional<String> extractJwtClaim(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) return Optional.empty();
        String token = authorizationHeader.trim();
        if (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
            token = token.substring(7).trim();
        }
        String[] parts = token.split("\\.");
        if (parts.length < 2) return Optional.empty();
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
            String json = new String(decoded, StandardCharsets.UTF_8);
            Pattern p = Pattern.compile("\"" + Pattern.quote(jwtClaimName) + "\"\\s*:\\s*\"([^\"]+)\"");
            Matcher m = p.matcher(json);
            return m.find() ? Optional.of(m.group(1)) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public static final class Builder {
        private List<Source> priorityOrder = List.of(Source.HEADER, Source.SUBDOMAIN, Source.JWT_CLAIM);
        private String headerName = "X-Tenant-Id";
        private String baseDomain = "example.com";
        private String jwtClaimName = "tenant_id";
        private Pattern tenantIdPattern = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9_-]{1,63}$");

        public Builder priorityOrder(Source... sources) {
            this.priorityOrder = List.of(sources);
            return this;
        }

        public Builder headerName(String headerName) {
            this.headerName = Objects.requireNonNull(headerName, "headerName");
            return this;
        }

        public Builder baseDomain(String baseDomain) {
            this.baseDomain = baseDomain;
            return this;
        }

        public Builder jwtClaimName(String jwtClaimName) {
            this.jwtClaimName = Objects.requireNonNull(jwtClaimName, "jwtClaimName");
            return this;
        }

        public Builder tenantIdPattern(String regex) {
            this.tenantIdPattern = Pattern.compile(regex);
            return this;
        }

        public TenantContextResolver build() {
            return new TenantContextResolver(priorityOrder, headerName, baseDomain, jwtClaimName, tenantIdPattern);
        }
    }
}
