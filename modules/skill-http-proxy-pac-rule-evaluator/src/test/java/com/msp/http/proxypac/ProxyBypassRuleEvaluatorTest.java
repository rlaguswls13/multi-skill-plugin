package com.msp.http.proxypac;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProxyBypassRuleEvaluatorTest {

    @Test
    void matchesDomainSuffixesWildcardsAndPorts() {
        var eval = new ProxyBypassRuleEvaluator("localhost, .corp.local, *.internal:8080");
        assertTrue(eval.shouldBypass("localhost", 80));
        assertTrue(eval.shouldBypass("db.corp.local", 5432));
        assertTrue(eval.shouldBypass("svc.internal", 8080));
        assertFalse(eval.shouldBypass("svc.internal", 9090));
        assertFalse(eval.shouldBypass("public.example.com", 443));
    }

    @Test
    void matchesIpv4CidrBlocks() {
        var eval = new ProxyBypassRuleEvaluator("10.0.0.0/8, 192.168.1.0/24");
        assertTrue(eval.shouldBypass("10.24.1.5", 443));
        assertTrue(eval.shouldBypass("192.168.1.42", 80));
        assertFalse(eval.shouldBypass("192.168.2.1", 80));
    }

    @Test
    void wildcardStarBypassesEverything() {
        var eval = new ProxyBypassRuleEvaluator("*");
        assertTrue(eval.shouldBypass("anything.example.org", 443));
    }
}
