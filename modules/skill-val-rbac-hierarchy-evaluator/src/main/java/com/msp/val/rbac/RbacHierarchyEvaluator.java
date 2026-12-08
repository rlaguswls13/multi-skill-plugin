package com.msp.val.rbac;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 hierarchical RBAC evaluator supporting:
 * <ul>
 *   <li>Transitive role inheritance with cycle protection (BFS with visited set)</li>
 *   <li>Colon-delimited wildcard permissions (e.g. {@code *}, {@code orders:*}, {@code orders:*:read})</li>
 *   <li>Explicit deny precedence over any direct or inherited allow permission</li>
 *   <li>Effective role and permission resolution</li>
 * </ul>
 */
public final class RbacHierarchyEvaluator {

    private final Map<String, RoleDefinition> roles;

    public RbacHierarchyEvaluator(Collection<RoleDefinition> definitions) {
        if (definitions == null) {
            throw new IllegalArgumentException("Role definitions must not be null");
        }
        Map<String, RoleDefinition> map = new LinkedHashMap<>();
        for (RoleDefinition def : definitions) {
            if (def == null) {
                throw new IllegalArgumentException("Role definition must not be null");
            }
            map.put(def.name(), def);
        }
        this.roles = Collections.unmodifiableMap(map);
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Resolves all effective roles (assigned roles plus all transitively inherited parent roles)
     * in deterministic breadth-first order, safely ignoring cycles and unknown parent references.
     */
    public Set<String> resolveEffectiveRoles(Collection<String> assignedRoles) {
        if (assignedRoles == null) {
            throw new IllegalArgumentException("Assigned roles must not be null");
        }
        Set<String> visited = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        for (String role : assignedRoles) {
            if (role == null || role.isBlank()) {
                throw new IllegalArgumentException("Assigned role name must not be null or blank");
            }
            String trimmed = role.trim();
            if (roles.containsKey(trimmed) && visited.add(trimmed)) {
                queue.add(trimmed);
            }
        }
        while (!queue.isEmpty()) {
            String current = queue.poll();
            RoleDefinition def = roles.get(current);
            if (def == null) {
                continue;
            }
            for (String parent : def.parents()) {
                if (roles.containsKey(parent) && visited.add(parent)) {
                    queue.add(parent);
                }
            }
        }
        return Collections.unmodifiableSet(visited);
    }

    /**
     * Resolves aggregated effective roles, raw allow permissions, deny permissions,
     * and effective allow permissions (allows not shadowed by any deny rule).
     */
    public EffectivePermissions resolveEffectivePermissions(Collection<String> assignedRoles) {
        Set<String> effectiveRoles = resolveEffectiveRoles(assignedRoles);
        Set<String> allows = new LinkedHashSet<>();
        Set<String> denies = new LinkedHashSet<>();

        for (String roleName : effectiveRoles) {
            RoleDefinition def = roles.get(roleName);
            if (def != null) {
                allows.addAll(def.allowPermissions());
                denies.addAll(def.denyPermissions());
            }
        }

        Set<String> effectiveAllows = new LinkedHashSet<>();
        for (String allowPerm : allows) {
            boolean shadowedByDeny = false;
            for (String denyPattern : denies) {
                if (matchesPermission(denyPattern, allowPerm)) {
                    shadowedByDeny = true;
                    break;
                }
            }
            if (!shadowedByDeny) {
                effectiveAllows.add(allowPerm);
            }
        }

        return new EffectivePermissions(
                effectiveRoles,
                Collections.unmodifiableSet(allows),
                Collections.unmodifiableSet(denies),
                Collections.unmodifiableSet(effectiveAllows));
    }

    /**
     * Evaluates whether a subject holding {@code assignedRoles} is allowed to perform {@code permission}.
     * Explicit denies from any effective role always take precedence over allows.
     */
    public RbacDecision evaluate(Collection<String> assignedRoles, String permission) {
        if (permission == null || permission.isBlank()) {
            throw new IllegalArgumentException("Permission must not be null or blank");
        }
        String target = permission.trim();
        Set<String> effectiveRoles = resolveEffectiveRoles(assignedRoles);

        // Pass 1: Explicit deny precedence across all effective roles
        for (String roleName : effectiveRoles) {
            RoleDefinition def = roles.get(roleName);
            if (def == null) {
                continue;
            }
            for (String denyPattern : def.denyPermissions()) {
                if (matchesPermission(denyPattern, target)) {
                    return RbacDecision.deny(roleName, denyPattern);
                }
            }
        }

        // Pass 2: Allow matching across all effective roles
        for (String roleName : effectiveRoles) {
            RoleDefinition def = roles.get(roleName);
            if (def == null) {
                continue;
            }
            for (String allowPattern : def.allowPermissions()) {
                if (matchesPermission(allowPattern, target)) {
                    return RbacDecision.allow(roleName, allowPattern);
                }
            }
        }

        return RbacDecision.notApplicable(target);
    }

    public boolean isAllowed(Collection<String> assignedRoles, String permission) {
        return evaluate(assignedRoles, permission).allowed();
    }

    /**
     * Matches a colon-delimited permission pattern against a requested permission.
     * Supports:
     * <ul>
     *   <li>Global wildcard {@code *}</li>
     *   <li>Trailing subtree wildcard {@code orders:*} (matches {@code orders:read} and {@code orders:items:read})</li>
     *   <li>Single-segment wildcard {@code orders:*:read} (matches {@code orders:123:read})</li>
     * </ul>
     */
    public static boolean matchesPermission(String pattern, String permission) {
        if (pattern == null || permission == null || pattern.isBlank() || permission.isBlank()) {
            return false;
        }
        String p = pattern.trim();
        String t = permission.trim();
        if ("*".equals(p) || p.equals(t)) {
            return true;
        }
        String[] patternSegments = p.split(":", -1);
        String[] targetSegments = t.split(":", -1);

        for (int i = 0; i < patternSegments.length; i++) {
            String ps = patternSegments[i];
            boolean isLastPatternSegment = (i == patternSegments.length - 1);
            if ("*".equals(ps) && isLastPatternSegment) {
                // Trailing wildcard matches one or more remaining segments
                return targetSegments.length >= patternSegments.length;
            }
            if (i >= targetSegments.length) {
                return false;
            }
            if (!"*".equals(ps) && !ps.equals(targetSegments[i])) {
                return false;
            }
        }
        return patternSegments.length == targetSegments.length;
    }

    public static final class Builder {
        private final Map<String, RoleDefinition> roles = new LinkedHashMap<>();

        public Builder addRole(RoleDefinition roleDefinition) {
            Objects.requireNonNull(roleDefinition, "roleDefinition must not be null");
            roles.put(roleDefinition.name(), roleDefinition);
            return this;
        }

        public Builder addRole(
                String name,
                Collection<String> parents,
                Collection<String> allowPermissions,
                Collection<String> denyPermissions) {
            return addRole(RoleDefinition.of(name, parents, allowPermissions, denyPermissions));
        }

        public Builder addRole(String name, Collection<String> parents, Collection<String> allowPermissions) {
            return addRole(RoleDefinition.of(name, parents, allowPermissions, Set.of()));
        }

        public RbacHierarchyEvaluator build() {
            return new RbacHierarchyEvaluator(roles.values());
        }
    }
}
