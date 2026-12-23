package com.msp.net.ippolicy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IpAllowDenyCidrMatcherTest {

    @Test
    void denyOverridesAllowRegardlessOfPrefixLength() {
        var matcher = new IpAllowDenyCidrMatcher(IpAllowDenyCidrMatcher.Decision.DENY)
                .allow("10.0.0.0/24")
                .deny("10.0.0.0/8");
        assertEquals(IpAllowDenyCidrMatcher.Decision.DENY, matcher.evaluateDenyOverrides("10.0.0.5"));
        assertEquals(IpAllowDenyCidrMatcher.Decision.ALLOW, matcher.evaluateMostSpecific("10.0.0.5"));
    }

    @Test
    void allowsMatchingWhitelistedSubnets() {
        var matcher = new IpAllowDenyCidrMatcher(IpAllowDenyCidrMatcher.Decision.DENY)
                .allow("192.168.1.0/24");
        assertEquals(IpAllowDenyCidrMatcher.Decision.ALLOW, matcher.evaluateDenyOverrides("192.168.1.42"));
    }

    @Test
    void appliesDefaultDecisionWhenNoRuleMatches() {
        var matcher = new IpAllowDenyCidrMatcher(IpAllowDenyCidrMatcher.Decision.DENY)
                .allow("10.0.0.0/8");
        assertEquals(IpAllowDenyCidrMatcher.Decision.DENY, matcher.evaluateDenyOverrides("8.8.8.8"));
    }
}
