package com.msp.cloud.ipallowlist;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IpAllowlistSyncStoreTest {

    @Test
    void matchesIpv4AgainstSyncedCidrs() {
        IpAllowlistSyncStore store = new IpAllowlistSyncStore();
        store.sync(List.of("10.0.0.0/24", "192.168.1.50/32"));
        assertTrue(store.isAllowed("10.0.0.42"));
        assertTrue(store.isAllowed("192.168.1.50"));
        assertFalse(store.isAllowed("10.0.1.1"));
    }

    @Test
    void atomicallyReplacesRulesOnResync() {
        IpAllowlistSyncStore store = new IpAllowlistSyncStore();
        store.sync(List.of("10.0.0.0/8"));
        assertTrue(store.isAllowed("10.1.2.3"));
        store.sync(List.of("172.16.0.0/16"));
        assertFalse(store.isAllowed("10.1.2.3"));
        assertTrue(store.isAllowed("172.16.9.9"));
    }

    @Test
    void rejectsMalformedIpOrCidr() {
        IpAllowlistSyncStore store = new IpAllowlistSyncStore();
        assertThrows(IllegalArgumentException.class, () -> store.sync(List.of("10.0.0.0/33")));
        assertThrows(IllegalArgumentException.class, () -> store.isAllowed("999.0.0.1"));
    }
}
