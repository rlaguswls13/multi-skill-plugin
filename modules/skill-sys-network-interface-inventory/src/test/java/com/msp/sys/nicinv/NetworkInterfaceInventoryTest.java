package com.msp.sys.nicinv;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkInterfaceInventoryTest {

    @Test
    void collectsAtLeastOneInterfaceIncludingLoopback() throws Exception {
        var nics = NetworkInterfaceInventory.collectAll();
        assertFalse(nics.isEmpty());
        assertTrue(nics.stream().anyMatch(NetworkInterfaceInventory.NicInfo::loopback));
    }

    @Test
    void formatsMacAddressBytesCorrectly() {
        assertEquals("00:1A:2B:3C:4D:FF",
                NetworkInterfaceInventory.formatMac(new byte[]{0x00, 0x1A, 0x2B, 0x3C, 0x4D, (byte) 0xFF}));
    }

    @Test
    void handlesNullOrEmptyMacAddress() {
        assertEquals("", NetworkInterfaceInventory.formatMac(null));
        assertEquals("", NetworkInterfaceInventory.formatMac(new byte[0]));
    }
}
