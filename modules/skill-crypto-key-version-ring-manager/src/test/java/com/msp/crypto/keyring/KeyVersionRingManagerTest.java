package com.msp.crypto.keyring;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KeyVersionRingManagerTest {

    @Test
    void encryptRotateDecryptAndReEncrypt() {
        KeyVersionRingManager ring = new KeyVersionRingManager();
        ring.registerKey(1, KeyVersionRingManager.generateAes256Key(), true);

        String ctV1 = ring.encryptUtf8("customer-pii-123");
        assertTrue(ctV1.startsWith("v1:"));
        assertEquals("customer-pii-123", ring.decryptUtf8(ctV1));

        int v2 = ring.rotate(KeyVersionRingManager.generateAes256Key());
        assertEquals(2, v2);
        assertEquals(KeyVersionRingManager.KeyStatus.DECRYPT_ONLY, ring.statusOf(1));
        assertEquals(KeyVersionRingManager.KeyStatus.ACTIVE, ring.statusOf(2));

        // Legacy v1 still decrypts
        assertEquals("customer-pii-123", ring.decryptUtf8(ctV1));

        String ctV2 = ring.reEncryptIfNeeded(ctV1);
        assertTrue(ctV2.startsWith("v2:"));
        assertEquals("customer-pii-123", ring.decryptUtf8(ctV2));
    }

    @Test
    void revokeBlocksDecryptionAndProtectsActiveKey() {
        KeyVersionRingManager ring = new KeyVersionRingManager();
        ring.registerKey(1, KeyVersionRingManager.generateAes256Key(), true);
        String ctV1 = ring.encryptUtf8("secret");
        ring.rotate(KeyVersionRingManager.generateAes256Key());

        assertThrows(IllegalStateException.class, () -> ring.revoke(2));
        ring.revoke(1);
        assertEquals(KeyVersionRingManager.KeyStatus.REVOKED, ring.statusOf(1));
        assertThrows(IllegalStateException.class, () -> ring.decryptUtf8(ctV1));
    }

    @Test
    void rejectsInvalidKeyLengthAndMalformedToken() {
        KeyVersionRingManager ring = new KeyVersionRingManager();
        assertThrows(IllegalArgumentException.class, () -> ring.registerKey(1, new byte[10], true));
        assertThrows(IllegalStateException.class, ring::activeVersion);
        assertThrows(IllegalArgumentException.class, () -> ring.decrypt("bad-token"));
    }
}
