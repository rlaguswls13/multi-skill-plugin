package com.msp.val.ipgeopolicy;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IpCountryGeofencePolicyTest {

    @Test
    void enforcesAllowlistCaseInsensitively() {
        var policy = IpCountryGeofencePolicy.allowOnly(Set.of("KR", "US"), true);
        assertTrue(policy.isAllowed("kr"));
        assertFalse(policy.isAllowed("DE"));
        assertFalse(policy.isAllowed(null));
    }

    @Test
    void enforcesBlocklist() {
        var policy = IpCountryGeofencePolicy.block(Set.of("XX", "YY"), false);
        assertFalse(policy.isAllowed("xx"));
        assertTrue(policy.isAllowed("JP"));
        assertTrue(policy.isAllowed(""));
    }

    @Test
    void deniesUnknownInBlocklistWhenConfigured() {
        var policy = IpCountryGeofencePolicy.block(Set.of("XX"), true);
        assertFalse(policy.isAllowed(null));
    }
}
