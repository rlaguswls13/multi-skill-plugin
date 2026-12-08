package com.msp.net.macaddr;

/**
 * Output formatting styles for MAC addresses.
 */
public enum MacFormat {
    /** {@code 00:1a:2b:3c:4d:5e} */
    COLON_LOWER,
    /** {@code 00:1A:2B:3C:4D:5E} */
    COLON_UPPER,
    /** {@code 00-1a-2b-3c-4d-5e} */
    HYPHEN_LOWER,
    /** {@code 00-1A-2B-3C-4D-5E} */
    HYPHEN_UPPER,
    /** {@code 001a.2b3c.4d5e} (Cisco IOS notation) */
    CISCO_DOT_LOWER,
    /** {@code 001A.2B3C.4D5E} */
    CISCO_DOT_UPPER,
    /** {@code 001a2b3c4d5e} */
    BARE_LOWER,
    /** {@code 001A2B3C4D5E} */
    BARE_UPPER
}
