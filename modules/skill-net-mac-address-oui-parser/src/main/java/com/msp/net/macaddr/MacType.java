package com.msp.net.macaddr;

/**
 * Extended Unique Identifier (EUI) length type for a MAC address.
 */
public enum MacType {
    /** Standard 48-bit (6-byte) IEEE 802 MAC address. */
    EUI_48(6),
    /** Extended 64-bit (8-byte) EUI-64 address (IEEE 802.15.4 / IPv6 interface ID). */
    EUI_64(8);

    private final int byteLength;

    MacType(int byteLength) {
        this.byteLength = byteLength;
    }

    public int byteLength() {
        return byteLength;
    }
}
