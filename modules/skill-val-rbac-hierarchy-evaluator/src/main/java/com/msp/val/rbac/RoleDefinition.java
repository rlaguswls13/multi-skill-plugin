package com.msp.val.rbac;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Immutable RBAC role definition containing parent roles, allowed permissions, and explicitly denied permissions.
 */
public record RoleDefinition(
        String name,
        Set<String> parents,
        Set<String> allowPermissions,
        Set<String> denyPermissions
) {
    public RoleDefinition {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Role name must not be null or blank");
        }
        name = name.trim();
        parents = sanitizeSet(parents, "Parent role");
        allowPermissions = sanitizeSet(allowPermissions, "Allow permission");
        denyPermissions = sanitizeSet(denyPermissions, "Deny permission");
    }

    public static RoleDefinition of(
            String name,
            Collection<String> parents,
            Collection<String> allowPermissions,
            Collection<String> denyPermissions) {
        return new RoleDefinition(
                name,
                parents == null ? Set.of() : new LinkedHashSet<>(parents),
                allowPermissions == null ? Set.of() : new LinkedHashSet<>(allowPermissions),
                denyPermissions == null ? Set.of() : new LinkedHashSet<>(denyPermissions));
    }

    private static Set<String> sanitizeSet(Set<String> values, String label) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        Set<String> copy = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(label + " must not be null or blank");
            }
            copy.add(value.trim());
        }
        return Collections.unmodifiableSet(copy);
    }
}
