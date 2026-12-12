package com.msp.val.aclbitmask;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.msp.val.aclbitmask.AclPermission.*;
import static org.junit.jupiter.api.Assertions.*;

class AclBitmaskResourceGuardTest {

    @Test
    void evaluatesOwnerGroupAndPublicScopes() {
        ResourceAcl acl = ResourceAcl.builder("u-owner")
                .ownerAllow(ALL)
                .group("g-eng", READ | WRITE)
                .publicAllow(READ)
                .build();

        AclPrincipal owner = AclPrincipal.of("u-owner");
        AclPrincipal engineer = AclPrincipal.of("u-dev", "g-eng");
        AclPrincipal guest = AclPrincipal.of("u-guest");

        assertTrue(AclBitmaskResourceGuard.isAllowed(acl, owner, READ | WRITE | DELETE | ADMIN | SHARE));
        assertTrue(AclBitmaskResourceGuard.isAllowed(acl, engineer, READ | WRITE));
        assertFalse(AclBitmaskResourceGuard.isAllowed(acl, engineer, DELETE));
        assertTrue(AclBitmaskResourceGuard.isAllowed(acl, guest, READ));
        assertFalse(AclBitmaskResourceGuard.isAllowed(acl, guest, WRITE));
    }

    @Test
    void explicitDenyBitmaskTakesPrecedenceOverAllow() {
        ResourceAcl acl = ResourceAcl.builder("u-owner")
                .ownerAllow(READ | WRITE | DELETE | SHARE)
                .group("g-restricted", READ | WRITE)
                .groupDeny(DELETE | SHARE)
                .build();

        // Owner is also in g-restricted -> DELETE & SHARE explicitly denied
        AclPrincipal restrictedOwner = AclPrincipal.of("u-owner", "g-restricted");

        assertTrue(AclBitmaskResourceGuard.isAllowed(acl, restrictedOwner, READ | WRITE));
        AclEvaluation eval = AclBitmaskResourceGuard.evaluate(acl, restrictedOwner, DELETE);
        assertFalse(eval.allowed());
        assertEquals(DELETE, eval.missingMask());
        assertEquals(READ | WRITE, eval.effectiveMask());
        assertTrue(eval.reason().contains("explicit deny"));
    }

    @Test
    void compoundPermissionReportsExactMissingBits() {
        ResourceAcl acl = ResourceAcl.builder("u-owner")
                .group("g-ops", READ | SHARE)
                .build();

        AclEvaluation eval = AclBitmaskResourceGuard.evaluate(
                acl, AclPrincipal.of("u-ops", "g-ops"), READ | WRITE | DELETE | SHARE);
        assertFalse(eval.allowed());
        assertEquals(WRITE | DELETE, eval.missingMask());
        assertEquals(List.of("WRITE", "DELETE"), AclPermission.describe(eval.missingMask()));
    }

    @Test
    void perPrincipalAllowAndDenyOverridesWork() {
        ResourceAcl acl = ResourceAcl.builder("u-owner")
                .ownerAllow(ALL)
                .publicAllow(READ)
                .principalAllow("u-contractor", WRITE)
                .principalDeny("u-banned", READ)
                .build();

        assertEquals(READ | WRITE, AclBitmaskResourceGuard.effectiveMask(acl, AclPrincipal.of("u-contractor")));
        assertFalse(AclBitmaskResourceGuard.isAllowed(acl, AclPrincipal.of("u-banned"), READ));
    }

    @Test
    void symbolicAndDescribeFormattingAreAccurate() {
        assertEquals("rwdas", AclPermission.toSymbolic(ALL));
        assertEquals("rw---", AclPermission.toSymbolic(combine(READ, WRITE)));
        assertEquals("-----", AclPermission.toSymbolic(NONE));
        assertEquals(List.of("READ", "ADMIN", "SHARE"), AclPermission.describe(READ | ADMIN | SHARE));
        assertTrue(AclPermission.hasAll(READ | WRITE | DELETE, READ | DELETE));
        assertTrue(AclPermission.hasAny(READ, READ | WRITE));
    }

    @Test
    void rejectsInvalidBitmasksAndNullInputs() {
        ResourceAcl acl = ResourceAcl.builder("u-owner").ownerAllow(READ).build();
        AclPrincipal owner = AclPrincipal.of("u-owner");

        assertThrows(IllegalArgumentException.class, () -> AclBitmaskResourceGuard.evaluate(acl, owner, NONE));
        assertThrows(IllegalArgumentException.class, () -> AclBitmaskResourceGuard.evaluate(acl, owner, -1));
        assertThrows(IllegalArgumentException.class, () -> AclBitmaskResourceGuard.evaluate(acl, owner, 32));
        assertThrows(IllegalArgumentException.class, () -> AclBitmaskResourceGuard.evaluate(null, owner, READ));
        assertThrows(IllegalArgumentException.class, () -> ResourceAcl.builder(" ").build());
    }
}
