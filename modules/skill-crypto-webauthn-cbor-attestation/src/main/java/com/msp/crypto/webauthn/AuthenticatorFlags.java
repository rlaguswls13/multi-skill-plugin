package com.msp.crypto.webauthn;

/**
 * Decoded WebAuthn FIDO2 AuthenticatorData flags byte (W3C WebAuthn Level 3 Section 6.1).
 * <ul>
 *   <li>Bit 0 (0x01): UP — User Present</li>
 *   <li>Bit 2 (0x04): UV — User Verified</li>
 *   <li>Bit 3 (0x08): BE — Backup Eligibility</li>
 *   <li>Bit 4 (0x10): BS — Backup State</li>
 *   <li>Bit 6 (0x40): AT — Attested credential data included</li>
 *   <li>Bit 7 (0x80): ED — Extension data included</li>
 * </ul>
 */
public record AuthenticatorFlags(
        byte rawValue,
        boolean userPresent,
        boolean userVerified,
        boolean backupEligible,
        boolean backupState,
        boolean attestedCredentialDataIncluded,
        boolean extensionDataIncluded) {

    public static final int FLAG_UP = 0x01;
    public static final int FLAG_UV = 0x04;
    public static final int FLAG_BE = 0x08;
    public static final int FLAG_BS = 0x10;
    public static final int FLAG_AT = 0x40;
    public static final int FLAG_ED = 0x80;

    public static AuthenticatorFlags fromByte(byte flagsByte) {
        int unsigned = Byte.toUnsignedInt(flagsByte);
        return new AuthenticatorFlags(
                flagsByte,
                (unsigned & FLAG_UP) != 0,
                (unsigned & FLAG_UV) != 0,
                (unsigned & FLAG_BE) != 0,
                (unsigned & FLAG_BS) != 0,
                (unsigned & FLAG_AT) != 0,
                (unsigned & FLAG_ED) != 0
        );
    }
}
