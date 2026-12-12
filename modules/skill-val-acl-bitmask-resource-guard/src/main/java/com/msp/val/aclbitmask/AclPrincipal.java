package com.msp.val.aclbitmask;

import java.util.Set;

/**
 * Authenticated principal with group memberships for ACL evaluation.
 */
public record AclPrincipal(String principalId, Set<String> groupIds) {

    public AclPrincipal {
        if (principalId == null || principalId.isBlank()) {
            throw new IllegalArgumentException("principalId must not be null or blank");
        }
        principalId = principalId.trim();
        groupIds = groupIds == null ? Set.of() : Set.copyOf(groupIds);
    }

    public static AclPrincipal of(String principalId, String... groups) {
        return new AclPrincipal(principalId, groups == null ? Set.of() : Set.of(groups));
    }
}
