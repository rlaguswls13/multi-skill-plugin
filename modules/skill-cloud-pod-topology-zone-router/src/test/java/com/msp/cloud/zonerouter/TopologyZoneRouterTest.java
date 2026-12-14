package com.msp.cloud.zonerouter;

import com.msp.cloud.zonerouter.TopologyZoneRouter.Endpoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TopologyZoneRouterTest {

    @Test
    void prefersHealthyLocalZoneEndpointsOverRemoteZones() {
        var router = new TopologyZoneRouter(List.of(
                new Endpoint("p1", "ap-northeast-2a", "10.0.1.1:8080", true),
                new Endpoint("p2", "ap-northeast-2c", "10.0.2.1:8080", true)
        ));
        var sel = router.select("ap-northeast-2a").orElseThrow();
        assertTrue(sel.localZone());
        assertEquals("p1", sel.endpoint().id());
    }

    @Test
    void fallsBackToRemoteZoneWhenLocalZoneIsUnhealthy() {
        var router = new TopologyZoneRouter(List.of(
                new Endpoint("p1", "ap-northeast-2a", "10.0.1.1:8080", false),
                new Endpoint("p2", "ap-northeast-2c", "10.0.2.1:8080", true)
        ));
        var sel = router.select("ap-northeast-2a").orElseThrow();
        assertFalse(sel.localZone());
        assertEquals("p2", sel.endpoint().id());
    }

    @Test
    void returnsEmptyWhenNoHealthyEndpointsExist() {
        var router = new TopologyZoneRouter(List.of(new Endpoint("p1", "z1", "10.0.0.1", false)));
        assertTrue(router.select("z1").isEmpty());
    }
}
