package com.msp.val.rbac;

import java.util.Set;

/**
 * Aggregated effective roles and permissions resolved for a subject.
 */
public record EffectivePermissions(
        Set<String> roles,
        Set<String> allowPermissions,
        Set<String> denyPermissions,
        Set<String> effectiveAllowPermissions
) {
}
