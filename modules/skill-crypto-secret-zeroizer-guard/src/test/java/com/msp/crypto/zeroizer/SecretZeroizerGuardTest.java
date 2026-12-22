package com.msp.crypto.zeroizer;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class SecretZeroizerGuardTest {

    @Test
    void byteSecretZeroizesOnCloseAndBlocksReuse() {
        byte[] raw = "top-secret-key".getBytes(StandardCharsets.UTF_8);
        SecretZeroizerGuard.ByteSecret guard = SecretZeroizerGuard.ByteSecret.wrap(raw);
        assertEquals(raw.length, guard.length());
        assertFalse(guard.isZeroized());
        assertSame(raw, guard.expose());
        guard.close();

        assertTrue(guard.isZeroized());
        for (byte b : raw) {
            assertEquals(0, b);
        }
        assertThrows(IllegalStateException.class, guard::expose);
    }

    @Test
    void charSecretZeroizesEvenWhenActionThrows() {
        char[] password = "P@ssw0rd!".toCharArray();
        assertThrows(RuntimeException.class, () ->
                SecretZeroizerGuard.withCharSecret(password, chars -> {
                    assertEquals('P', chars[0]);
                    throw new RuntimeException("boom");
                }));
        for (char c : password) {
            assertEquals('\0', c);
        }
    }

    @Test
    void copyOfDoesNotMutateCallerArrayAndWipeHandlesNull() {
        byte[] original = new byte[]{1, 2, 3, 4};
        try (var copy = SecretZeroizerGuard.ByteSecret.copyOf(original)) {
            assertArrayEquals(original, copy.expose());
        }
        assertArrayEquals(new byte[]{1, 2, 3, 4}, original);

        assertDoesNotThrow(() -> SecretZeroizerGuard.wipe((byte[]) null));
        assertDoesNotThrow(() -> SecretZeroizerGuard.wipe((char[]) null));
        SecretZeroizerGuard.wipe(original);
        assertArrayEquals(new byte[]{0, 0, 0, 0}, original);
    }
}
