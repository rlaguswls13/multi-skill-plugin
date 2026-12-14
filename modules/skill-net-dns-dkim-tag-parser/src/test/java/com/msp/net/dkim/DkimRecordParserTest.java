package com.msp.net.dkim;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DkimRecordParserTest {

    @Test
    void parsesValidRsaDkimRecord() {
        String txt = "v=DKIM1; k=rsa; h=sha256:sha1; t=y:s; s=email; p=MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQ==";
        DkimRecordParser.DkimRecord rec = DkimRecordParser.parse(txt);

        assertEquals("DKIM1", rec.version());
        assertEquals("rsa", rec.keyType());
        assertFalse(rec.isRevoked());
        assertTrue(rec.isTestingMode());
        assertTrue(rec.isStrictSubdomain());
        assertEquals(List.of("sha256", "sha1"), rec.hashAlgorithms());
        assertEquals(List.of("email"), rec.serviceTypes());
    }

    @Test
    void detectsRevokedKeyWhenPTagIsEmpty() {
        DkimRecordParser.DkimRecord rec = DkimRecordParser.parse("v=DKIM1; k=ed25519; p=");
        assertTrue(rec.isRevoked());
        assertEquals("ed25519", rec.keyType());
    }

    @Test
    void appliesDefaultsForOptionalTags() {
        DkimRecordParser.DkimRecord rec = DkimRecordParser.parse("p=AQAB");
        assertEquals("DKIM1", rec.version());
        assertEquals("rsa", rec.keyType());
        assertEquals(List.of("*"), rec.serviceTypes());
        assertFalse(rec.isTestingMode());
    }

    @Test
    void rejectsMissingPTagOrInvalidVersion() {
        assertThrows(IllegalArgumentException.class, () -> DkimRecordParser.parse("v=DKIM1; k=rsa"));
        assertThrows(IllegalArgumentException.class, () -> DkimRecordParser.parse("v=DKIM2; p=AQAB"));
    }

    @Test
    void rejectsDuplicateTagsOrInvalidBase64() {
        assertThrows(IllegalArgumentException.class, () -> DkimRecordParser.parse("v=DKIM1; k=rsa; k=ed25519; p=AQAB"));
        assertThrows(IllegalArgumentException.class, () -> DkimRecordParser.parse("v=DKIM1; p=!!!invalid!!!"));
    }
}
