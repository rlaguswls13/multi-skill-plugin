package com.msp.net.lpmtrie;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CidrTrieLpmRouterTest {

    @Test
    void selectsLongestMatchingPrefix() {
        var router = new CidrTrieLpmRouter<String>();
        router.addRoute("0.0.0.0/0", "default-gw");
        router.addRoute("10.0.0.0/8", "corp-gw");
        router.addRoute("10.20.30.0/24", "dmz-gw");
        router.addRoute("10.20.30.5/32", "host-gw");

        assertEquals("host-gw", router.lookup("10.20.30.5").orElseThrow());
        assertEquals("dmz-gw", router.lookup("10.20.30.99").orElseThrow());
        assertEquals("corp-gw", router.lookup("10.99.0.1").orElseThrow());
        assertEquals("default-gw", router.lookup("8.8.8.8").orElseThrow());
    }

    @Test
    void returnsEmptyWhenNoRouteMatches() {
        var router = new CidrTrieLpmRouter<String>();
        router.addRoute("192.168.0.0/16", "lan");
        assertTrue(router.lookup("10.0.0.1").isEmpty());
    }

    @Test
    void rejectsInvalidCidrOrIp() {
        var router = new CidrTrieLpmRouter<String>();
        assertThrows(IllegalArgumentException.class, () -> router.addRoute("10.0.0.0/33", "x"));
        assertThrows(IllegalArgumentException.class, () -> router.lookup("300.0.0.1"));
    }
}
