package com.msp.fmt.openapi;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java lightweight OpenAPI 3.x structural validator operating on parsed Map representations.
 * Verifies {@code openapi} 3.x version, {@code info.title}/{@code info.version},
 * leading-{@code /} path keys, valid HTTP methods, and unique {@code operationId}s.
 */
public final class OpenApiSpecLiteValidator {

    private static final Set<String> HTTP_METHODS = Set.of(
            "get", "put", "post", "delete", "options", "head", "patch", "trace"
    );

    public record ValidationReport(boolean valid, List<String> errors) {
        public ValidationReport {
            errors = List.copyOf(errors);
        }
    }

    private OpenApiSpecLiteValidator() {
    }

    @SuppressWarnings("unchecked")
    public static ValidationReport validate(Map<String, Object> spec) {
        List<String> errors = new ArrayList<>();
        if (spec == null || spec.isEmpty()) {
            return new ValidationReport(false, List.of("Spec document must not be empty"));
        }

        Object versionObj = spec.get("openapi");
        if (!(versionObj instanceof String v) || !v.matches("3\\.[01]\\.\\d+")) {
            errors.add("Missing or invalid 'openapi' 3.x semantic version");
        }

        Object infoObj = spec.get("info");
        if (!(infoObj instanceof Map<?, ?> info)) {
            errors.add("Missing required 'info' object");
        } else {
            if (!(info.get("title") instanceof String t) || t.isBlank()) {
                errors.add("Missing required 'info.title'");
            }
            if (!(info.get("version") instanceof String iv) || iv.isBlank()) {
                errors.add("Missing required 'info.version'");
            }
        }

        Object pathsObj = spec.get("paths");
        if (!(pathsObj instanceof Map<?, ?> paths) || paths.isEmpty()) {
            errors.add("Missing or empty 'paths' object");
        } else {
            Set<String> seenOpIds = new HashSet<>();
            for (var pathEntry : paths.entrySet()) {
                String path = String.valueOf(pathEntry.getKey());
                if (!path.startsWith("/")) {
                    errors.add("Path key must start with '/': " + path);
                }
                if (!(pathEntry.getValue() instanceof Map<?, ?> methods)) {
                    errors.add("Path item must be an object: " + path);
                    continue;
                }
                for (var opEntry : methods.entrySet()) {
                    String method = String.valueOf(opEntry.getKey()).toLowerCase();
                    if (!HTTP_METHODS.contains(method)) continue;
                    if (opEntry.getValue() instanceof Map<?, ?> op) {
                        Object opIdObj = op.get("operationId");
                        if (opIdObj instanceof String opId && !opId.isBlank()) {
                            if (!seenOpIds.add(opId)) {
                                errors.add("Duplicate operationId: " + opId);
                            }
                        }
                        if (!(op.get("responses") instanceof Map<?, ?> resp) || resp.isEmpty()) {
                            errors.add("Operation " + method.toUpperCase() + " " + path + " missing 'responses'");
                        }
                    }
                }
            }
        }
        return new ValidationReport(errors.isEmpty(), errors);
    }
}
