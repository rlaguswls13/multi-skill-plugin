package com.msp.val.aclbitmask;

/**
 * Evaluates POSIX/resource bitmask ACLs across owner, group, public, and per-principal scopes
 * with explicit deny bitmask precedence ({@code effective = allow & ~deny}).
 */
public final class AclBitmaskResourceGuard {

    private AclBitmaskResourceGuard() {
    }

    public static AclEvaluation evaluate(ResourceAcl acl, AclPrincipal principal, int requiredMask) {
        if (acl == null) {
            throw new IllegalArgumentException("acl must not be null");
        }
        if (principal == null) {
            throw new IllegalArgumentException("principal must not be null");
        }
        AclPermission.validateMask(requiredMask, "requiredMask");
        if (requiredMask == AclPermission.NONE) {
            throw new IllegalArgumentException("requiredMask must request at least one permission bit");
        }

        int allow = acl.publicAllowMask();
        int deny = acl.publicDenyMask();

        if (acl.groupId() != null && principal.groupIds().contains(acl.groupId())) {
            allow |= acl.groupAllowMask();
            deny |= acl.groupDenyMask();
        }
        if (acl.ownerId().equals(principal.principalId())) {
            allow |= acl.ownerAllowMask();
            deny |= acl.ownerDenyMask();
        }

        Integer principalAllow = acl.principalAllowMasks().get(principal.principalId());
        if (principalAllow != null) {
            allow |= principalAllow;
        }
        Integer principalDeny = acl.principalDenyMasks().get(principal.principalId());
        if (principalDeny != null) {
            deny |= principalDeny;
        }

        int effective = allow & ~deny;
        int missing = requiredMask & ~effective;
        boolean allowed = missing == 0;

        String reason;
        if (allowed) {
            reason = "ALLOWED (effective=" + AclPermission.toSymbolic(effective) + ")";
        } else if ((missing & deny) != 0) {
            reason = "DENIED by explicit deny bitmask " + AclPermission.describe(missing & deny);
        } else {
            reason = "DENIED missing permissions " + AclPermission.describe(missing);
        }

        return new AclEvaluation(allowed, allow, deny, effective, missing, reason);
    }

    public static boolean isAllowed(ResourceAcl acl, AclPrincipal principal, int requiredMask) {
        return evaluate(acl, principal, requiredMask).allowed();
    }

    public static int effectiveMask(ResourceAcl acl, AclPrincipal principal) {
        if (acl == null) {
            throw new IllegalArgumentException("acl must not be null");
        }
        if (principal == null) {
            throw new IllegalArgumentException("principal must not be null");
        }
        int allow = acl.publicAllowMask();
        int deny = acl.publicDenyMask();

        if (acl.groupId() != null && principal.groupIds().contains(acl.groupId())) {
            allow |= acl.groupAllowMask();
            deny |= acl.groupDenyMask();
        }
        if (acl.ownerId().equals(principal.principalId())) {
            allow |= acl.ownerAllowMask();
            deny |= acl.ownerDenyMask();
        }
        allow |= acl.principalAllowMasks().getOrDefault(principal.principalId(), AclPermission.NONE);
        deny |= acl.principalDenyMasks().getOrDefault(principal.principalId(), AclPermission.NONE);

        return allow & ~deny;
    }
}
