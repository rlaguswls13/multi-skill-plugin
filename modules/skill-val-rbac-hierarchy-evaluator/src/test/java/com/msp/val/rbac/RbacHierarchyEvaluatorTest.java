package com.msp.val.rbac;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RbacHierarchyEvaluatorTest {

    @Test
    void multiLevelInheritanceGrantsInheritedPermissions() {
        RbacHierarchyEvaluator evaluator = RbacHierarchyEvaluator.builder()
                .addRole("viewer", List.of(), List.of("orders:read", "products:read"))
                .addRole("editor", List.of("viewer"), List.of("orders:write"))
                .addRole("admin", List.of("editor"), List.of("users:*"))
                .build();

        assertTrue(evaluator.isAllowed(List.of("admin"), "orders:read"));
        assertTrue(evaluator.isAllowed(List.of("admin"), "orders:write"));
        assertTrue(evaluator.isAllowed(List.of("admin"), "users:delete"));
        assertFalse(evaluator.isAllowed(List.of("viewer"), "orders:write"));
    }

    @Test
    void wildcardPermissionsMatchSubtreeAndMiddleSegments() {
        RbacHierarchyEvaluator evaluator = RbacHierarchyEvaluator.builder()
                .addRole("ops", List.of(), List.of("orders:*", "tenants:*:audit"))
                .addRole("superadmin", List.of(), List.of("*"))
                .build();

        assertTrue(evaluator.isAllowed(List.of("ops"), "orders:read"));
        assertTrue(evaluator.isAllowed(List.of("ops"), "orders:items:refund"));
        assertTrue(evaluator.isAllowed(List.of("ops"), "tenants:acme:audit"));
        assertFalse(evaluator.isAllowed(List.of("ops"), "tenants:acme:delete"));
        assertFalse(evaluator.isAllowed(List.of("ops"), "orders"));
        assertTrue(evaluator.isAllowed(List.of("superadmin"), "anything:at:all"));
    }

    @Test
    void explicitDenyTakesPrecedenceOverAllow() {
        RbacHierarchyEvaluator evaluator = RbacHierarchyEvaluator.builder()
                .addRole("base_admin", List.of(), List.of("orders:*"))
                .addRole("restricted_admin", List.of("base_admin"), List.of("orders:delete"), List.of("orders:delete"))
                .build();

        RbacDecision decision = evaluator.evaluate(List.of("restricted_admin"), "orders:delete");
        assertFalse(decision.allowed());
        assertEquals(Effect.DENY, decision.effect());
        assertEquals("restricted_admin", decision.matchedRole());
        assertEquals("orders:delete", decision.matchedPermission());

        RbacDecision readDecision = evaluator.evaluate(List.of("restricted_admin"), "orders:read");
        assertTrue(readDecision.allowed());
        assertEquals(Effect.ALLOW, readDecision.effect());
        assertEquals("base_admin", readDecision.matchedRole());
    }

    @Test
    void cycleProtectionPreventsInfiniteRecursion() {
        RbacHierarchyEvaluator evaluator = RbacHierarchyEvaluator.builder()
                .addRole("roleA", List.of("roleB"), List.of("a:read"))
                .addRole("roleB", List.of("roleC"), List.of("b:read"))
                .addRole("roleC", List.of("roleA", "roleC"), List.of("c:read"))
                .build();

        Set<String> effectiveRoles = evaluator.resolveEffectiveRoles(List.of("roleA"));
        assertEquals(Set.of("roleA", "roleB", "roleC"), effectiveRoles);
        assertTrue(evaluator.isAllowed(List.of("roleA"), "c:read"));
        assertFalse(evaluator.isAllowed(List.of("roleA"), "d:read"));
    }

    @Test
    void resolveEffectivePermissionsFiltersShadowedAllows() {
        RbacHierarchyEvaluator evaluator = RbacHierarchyEvaluator.builder()
                .addRole("support", List.of(), List.of("orders:read", "orders:refund", "tickets:write"))
                .addRole("junior_support", List.of("support"), List.of(), List.of("orders:refund"))
                .build();

        EffectivePermissions perms = evaluator.resolveEffectivePermissions(List.of("junior_support"));
        assertEquals(Set.of("junior_support", "support"), perms.roles());
        assertEquals(Set.of("orders:read", "orders:refund", "tickets:write"), perms.allowPermissions());
        assertEquals(Set.of("orders:refund"), perms.denyPermissions());
        assertEquals(Set.of("orders:read", "tickets:write"), perms.effectiveAllowPermissions());
    }

    @Test
    void unknownRolesAndInvalidInputsHandledSafely() {
        RbacHierarchyEvaluator evaluator = RbacHierarchyEvaluator.builder()
                .addRole("viewer", List.of("missing_parent"), List.of("orders:read"))
                .build();

        RbacDecision unknown = evaluator.evaluate(List.of("ghost_role"), "orders:read");
        assertFalse(unknown.allowed());
        assertEquals(Effect.NOT_APPLICABLE, unknown.effect());

        assertTrue(evaluator.isAllowed(List.of("viewer"), "orders:read"));
        assertThrows(IllegalArgumentException.class, () -> evaluator.evaluate(null, "orders:read"));
        assertThrows(IllegalArgumentException.class, () -> evaluator.evaluate(List.of("viewer"), " "));
        assertThrows(IllegalArgumentException.class, () -> RoleDefinition.of(" ", List.of(), List.of(), List.of()));
    }
}
