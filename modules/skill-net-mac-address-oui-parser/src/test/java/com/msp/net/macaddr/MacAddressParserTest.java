package com.msp.net.macaddr;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MacAddressParserTest {

    @Test
    void parsesColonHyphenCiscoAndBareFormatsToSameMacAddress() {
        MacAddress colon = MacAddressParser.parse("00:1A:2B:3C:4D:5E");
        MacAddress hyphen = MacAddressParser.parse("00-1a-2b-3c-4d-5e");
        MacAddress cisco = MacAddressParser.parse("001a.2b3c.4d5e");
        MacAddress bare = MacAddressParser.parse("001A2B3C4D5E");

        assertEquals(colon, hyphen);
        assertEquals(colon, cisco);
        assertEquals(colon, bare);
        assertEquals(MacType.EUI_48, colon.type());
        assertEquals("00:1a:2b:3c:4d:5e", colon.toCanonical());
    }

    @Test
    void formatsIntoAllCanonicalRepresentations() {
        MacAddress mac = MacAddressParser.parse("00:1a:2b:3c:4d:5e");
        assertEquals("00:1a:2b:3c:4d:5e", mac.format(MacFormat.COLON_LOWER));
        assertEquals("00:1A:2B:3C:4D:5E", mac.format(MacFormat.COLON_UPPER));
        assertEquals("00-1a-2b-3c-4d-5e", mac.format(MacFormat.HYPHEN_LOWER));
        assertEquals("00-1A-2B-3C-4D-5E", mac.format(MacFormat.HYPHEN_UPPER));
        assertEquals("001a.2b3c.4d5e", mac.format(MacFormat.CISCO_DOT_LOWER));
        assertEquals("001A.2B3C.4D5E", mac.format(MacFormat.CISCO_DOT_UPPER));
        assertEquals("001a2b3c4d5e", mac.format(MacFormat.BARE_LOWER));
        assertEquals("001A2B3C4D5E", mac.format(MacFormat.BARE_UPPER));
    }

    @Test
    void extractsOuiAndInspectsUnicastMulticastAndUniversalLocalBits() {
        // 0x00 -> bit0=0 (unicast), bit1=0 (universal)
        MacAddress univUnicast = MacAddressParser.parse("00:1A:2B:3C:4D:5E");
        assertEquals("00:1A:2B", univUnicast.oui());
        assertEquals("001A2B", univUnicast.ouiHex());
        assertTrue(univUnicast.isUnicast());
        assertFalse(univUnicast.isMulticast());
        assertTrue(univUnicast.isUniversallyAdministered());
        assertFalse(univUnicast.isLocallyAdministered());
        assertFalse(univUnicast.isBroadcast());

        // 0x02 -> bit0=0 (unicast), bit1=1 (locally administered, e.g., Docker/VM)
        MacAddress localUnicast = MacAddressParser.parse("02:42:ac:11:00:02");
        assertTrue(localUnicast.isUnicast());
        assertTrue(localUnicast.isLocallyAdministered());

        // 0x01 -> bit0=1 (multicast, e.g., IPv4 multicast MAC 01:00:5e:00:00:01)
        MacAddress multicast = MacAddressParser.parse("01:00:5e:00:00:01");
        assertTrue(multicast.isMulticast());
        assertFalse(multicast.isBroadcast());

        // Broadcast FF:FF:FF:FF:FF:FF
        MacAddress broadcast = MacAddressParser.parse("ff-ff-ff-ff-ff-ff");
        assertTrue(broadcast.isBroadcast());
        assertTrue(broadcast.isMulticast());
        assertTrue(broadcast.isLocallyAdministered());
    }

    @Test
    void parsesEui64AndConvertsEui48ToModifiedEui64() {
        MacAddress eui64 = MacAddressParser.parse("001a.2bff.fe3c.4d5e");
        assertEquals(MacType.EUI_64, eui64.type());
        assertEquals("00:1a:2b:ff:fe:3c:4d:5e", eui64.toCanonical());

        MacAddress eui48 = MacAddressParser.parse("00:1a:2b:3c:4d:5e");
        assertEquals(eui64, eui48.toEui64());
        // Modified EUI-64 flips bit 1 (0x00 ^ 0x02 = 0x02)
        assertEquals("02:1a:2b:ff:fe:3c:4d:5e", eui48.toModifiedEui64().toCanonical());
    }

    @Test
    void rejectsMalformedMixedDelimiterAndInvalidLengthInputs() {
        assertFalse(MacAddressParser.isValid(null));
        assertFalse(MacAddressParser.isValid(""));
        assertFalse(MacAddressParser.isValid("00:1A-2B:3C-4D:5E"));
        assertFalse(MacAddressParser.isValid("00:1A:2B:3C:4D"));
        assertFalse(MacAddressParser.isValid("00:1G:2B:3C:4D:5E"));
        assertFalse(MacAddressParser.isValid("001a.2b3c.4d5"));
        assertThrows(IllegalArgumentException.class, () -> MacAddressParser.parse("00:1:2B:3C:4D:5E"));
    }
}
