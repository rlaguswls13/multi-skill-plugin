package com.msp.net.macaddr;

import java.util.Arrays;
import java.util.Objects;

/**
 * Immutable value object representing an IEEE 802 EUI-48 or EUI-64 MAC address.
 */
public final class MacAddress {

    private static final char[] HEX_LOWER = "0123456789abcdef".toCharArray();
    private static final char[] HEX_UPPER = "0123456789ABCDEF".toCharArray();

    private final byte[] bytes;
    private final MacType type;

    MacAddress(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        if (bytes.length == 6) {
            this.type = MacType.EUI_48;
        } else if (bytes.length == 8) {
            this.type = MacType.EUI_64;
        } else {
            throw new IllegalArgumentException("MAC address must be 6 (EUI-48) or 8 (EUI-64) bytes, got: " + bytes.length);
        }
        this.bytes = Arrays.copyOf(bytes, bytes.length);
    }

    public MacType type() {
        return type;
    }

    /**
     * Returns a defensive copy of the underlying raw address bytes (6 or 8 bytes).
     */
    public byte[] bytes() {
        return Arrays.copyOf(bytes, bytes.length);
    }

    /**
     * Returns the 24-bit Organizationally Unique Identifier (OUI) in uppercase colon format (e.g. {@code "00:1A:2B"}).
     */
    public String oui() {
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                sb.append(':');
            }
            appendByte(sb, bytes[i], HEX_UPPER);
        }
        return sb.toString();
    }

    /**
     * Returns the 24-bit OUI as 6 uppercase hexadecimal characters (e.g. {@code "001A2B"}).
     */
    public String ouiHex() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 3; i++) {
            appendByte(sb, bytes[i], HEX_UPPER);
        }
        return sb.toString();
    }

    /**
     * Returns {@code true} if the I/G (Individual/Group) bit (bit 0 of first octet) is set (multicast).
     */
    public boolean isMulticast() {
        return (bytes[0] & 0x01) != 0;
    }

    /**
     * Returns {@code true} if the I/G bit is clear (unicast).
     */
    public boolean isUnicast() {
        return !isMulticast();
    }

    /**
     * Returns {@code true} if every byte is {@code 0xFF} (broadcast address).
     */
    public boolean isBroadcast() {
        for (byte b : bytes) {
            if (b != (byte) 0xFF) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns {@code true} if the U/L (Universal/Local) bit (bit 1 of first octet) is set (locally administered).
     */
    public boolean isLocallyAdministered() {
        return (bytes[0] & 0x02) != 0;
    }

    /**
     * Returns {@code true} if the U/L bit is clear (universally administered / IEEE OUI-assigned).
     */
    public boolean isUniversallyAdministered() {
        return !isLocallyAdministered();
    }

    /**
     * Formats this MAC address using the requested {@link MacFormat}.
     */
    public String format(MacFormat format) {
        Objects.requireNonNull(format, "format must not be null");
        return switch (format) {
            case COLON_LOWER -> formatSeparated(':', 1, HEX_LOWER);
            case COLON_UPPER -> formatSeparated(':', 1, HEX_UPPER);
            case HYPHEN_LOWER -> formatSeparated('-', 1, HEX_LOWER);
            case HYPHEN_UPPER -> formatSeparated('-', 1, HEX_UPPER);
            case CISCO_DOT_LOWER -> formatSeparated('.', 2, HEX_LOWER);
            case CISCO_DOT_UPPER -> formatSeparated('.', 2, HEX_UPPER);
            case BARE_LOWER -> formatBare(HEX_LOWER);
            case BARE_UPPER -> formatBare(HEX_UPPER);
        };
    }

    /**
     * Returns the canonical lowercase colon-separated format (e.g. {@code "00:1a:2b:3c:4d:5e"}).
     */
    public String toCanonical() {
        return format(MacFormat.COLON_LOWER);
    }

    /**
     * Expands an EUI-48 address to EUI-64 by inserting {@code FF:FE} between the OUI and NIC bytes.
     * If already EUI-64, returns {@code this}.
     */
    public MacAddress toEui64() {
        if (type == MacType.EUI_64) {
            return this;
        }
        byte[] eui64 = new byte[8];
        eui64[0] = bytes[0];
        eui64[1] = bytes[1];
        eui64[2] = bytes[2];
        eui64[3] = (byte) 0xFF;
        eui64[4] = (byte) 0xFE;
        eui64[5] = bytes[3];
        eui64[6] = bytes[4];
        eui64[7] = bytes[5];
        return new MacAddress(eui64);
    }

    /**
     * Converts this address to RFC 4291 Modified EUI-64 format (expanding EUI-48 if needed and inverting the U/L bit).
     */
    public MacAddress toModifiedEui64() {
        byte[] eui64 = toEui64().bytes();
        eui64[0] = (byte) (eui64[0] ^ 0x02);
        return new MacAddress(eui64);
    }

    private String formatSeparated(char sep, int bytesPerGroup, char[] alphabet) {
        StringBuilder sb = new StringBuilder(bytes.length * 3);
        for (int i = 0; i < bytes.length; i++) {
            if (i > 0 && i % bytesPerGroup == 0) {
                sb.append(sep);
            }
            appendByte(sb, bytes[i], alphabet);
        }
        return sb.toString();
    }

    private String formatBare(char[] alphabet) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            appendByte(sb, b, alphabet);
        }
        return sb.toString();
    }

    private static void appendByte(StringBuilder sb, byte b, char[] alphabet) {
        int v = b & 0xFF;
        sb.append(alphabet[v >>> 4]);
        sb.append(alphabet[v & 0x0F]);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MacAddress other)) {
            return false;
        }
        return Arrays.equals(this.bytes, other.bytes);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(bytes);
    }

    @Override
    public String toString() {
        return toCanonical();
    }
}
