package com.msp.val.rbac;

/**
 * Detailed authorization evaluation result from {@link RbacHierarchyEvaluator}.
 */
public record RbacDecision(
        boolean allowed,
        Effect effect,
        String matchedRole,
        String matchedPermission,
        String reason
) {
    public static RbacDecision allow(String role, String permission) {
        return new RbacDecision(
                true,
                Effect.ALLOW,
                role,
                permission,
                "Allowed by role '" + role + "' matching '" + permission + "'");
    }

    public static RbacDecision deny(String role, String permission) {
        return new RbacDecision(
                false,
                Effect.DENY,
                role,
                permission,
                "Explicitly denied by role '" + role + "' matching '" + permission + "'");
    }

    public static RbacDecision notApplicable(String requestedPermission) {
        return new RbacDecision(
                false,
                Effect.NOT_APPLICABLE,
                null,
                null,
                "No matching allow or deny rule found for '" + requestedPermission + "'");
    }
}
