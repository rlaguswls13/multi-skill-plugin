package com.msp.http.apiversion;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves API versions from URL path, custom header, Accept vendor media type, or query param.
 */
public final class ApiVersionHeaderRouter {

    public enum Source { PATH, HEADER, MEDIA_TYPE, QUERY, DEFAULT }

    public record RequestContext(String path, Map<String, String> headers, Map<String, String> queryParams) {
    }

    public record Resolution(String version, Source source, boolean supported) {
    }

    private static final Pattern PATH_VERSION = Pattern.compile("^/v(\\d+(?:\\.\\d+)?)(?:/|$)");
    private static final Pattern VENDOR_MEDIA = Pattern.compile("application/vnd\\.[a-zA-Z0-9._-]+\\.v(\\d+(?:\\.\\d+)?)\\+[a-zA-Z0-9.-]+");

    private final String headerName;
    private final String queryParamName;
    private final String defaultVersion;
    private final Set<String> supportedVersions;
    private final List<Source> precedence;

    public ApiVersionHeaderRouter(
            String headerName,
            String queryParamName,
            String defaultVersion,
            Set<String> supportedVersions,
            List<Source> precedence
    ) {
        this.headerName = Objects.requireNonNull(headerName);
        this.queryParamName = Objects.requireNonNull(queryParamName);
        this.defaultVersion = Objects.requireNonNull(defaultVersion);
        this.supportedVersions = Set.copyOf(Objects.requireNonNull(supportedVersions));
        this.precedence = List.copyOf(Objects.requireNonNull(precedence));
    }

    public static ApiVersionHeaderRouter standard(String defaultVersion, Set<String> supportedVersions) {
        return new ApiVersionHeaderRouter(
                "X-API-Version",
                "api-version",
                defaultVersion,
                supportedVersions,
                List.of(Source.PATH, Source.HEADER, Source.MEDIA_TYPE, Source.QUERY)
        );
    }

    public Resolution resolve(RequestContext ctx) {
        Objects.requireNonNull(ctx, "ctx must not be null");
        for (Source s : precedence) {
            Optional<String> candidate = switch (s) {
                case PATH -> fromPath(ctx.path());
                case HEADER -> fromHeader(ctx.headers());
                case MEDIA_TYPE -> fromAccept(ctx.headers());
                case QUERY -> fromQuery(ctx.queryParams());
                case DEFAULT -> Optional.of(defaultVersion);
            };
            if (candidate.isPresent()) {
                String v = normalize(candidate.get());
                return new Resolution(v, s, supportedVersions.contains(v));
            }
        }
        String def = normalize(defaultVersion);
        return new Resolution(def, Source.DEFAULT, supportedVersions.contains(def));
    }

    private Optional<String> fromPath(String path) {
        if (path == null) return Optional.empty();
        Matcher m = PATH_VERSION.matcher(path);
        return m.find() ? Optional.of("v" + m.group(1)) : Optional.empty();
    }

    private Optional<String> fromHeader(Map<String, String> headers) {
        if (headers == null) return Optional.empty();
        for (var e : headers.entrySet()) {
            if (headerName.equalsIgnoreCase(e.getKey()) && e.getValue() != null && !e.getValue().isBlank()) {
                return Optional.of(e.getValue().trim());
            }
        }
        return Optional.empty();
    }

    private Optional<String> fromAccept(Map<String, String> headers) {
        if (headers == null) return Optional.empty();
        for (var e : headers.entrySet()) {
            if ("Accept".equalsIgnoreCase(e.getKey()) && e.getValue() != null) {
                Matcher m = VENDOR_MEDIA.matcher(e.getValue());
                if (m.find()) {
                    return Optional.of("v" + m.group(1));
                }
            }
        }
        return Optional.empty();
    }

    private Optional<String> fromQuery(Map<String, String> query) {
        if (query == null) return Optional.empty();
        String v = query.get(queryParamName);
        return (v != null && !v.isBlank()) ? Optional.of(v.trim()) : Optional.empty();
    }

    private static String normalize(String v) {
        String lower = v.trim().toLowerCase(Locale.ROOT);
        return lower.startsWith("v") ? lower : "v" + lower;
    }
}
