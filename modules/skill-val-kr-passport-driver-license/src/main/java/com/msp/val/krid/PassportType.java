package com.msp.val.krid;

/**
 * Classification of South Korean passport prefix codes.
 */
public enum PassportType {
    ORDINARY,    // M (일반여권)
    OFFICIAL,    // S / G (관용여권 / 단수)
    RESIDENCE,   // R (거주여권)
    DIPLOMATIC,  // D (외교관여권)
    UNKNOWN
}
