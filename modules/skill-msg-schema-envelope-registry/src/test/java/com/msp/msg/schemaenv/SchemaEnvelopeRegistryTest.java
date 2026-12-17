package com.msp.msg.schemaenv;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SchemaEnvelopeRegistryTest {

    @Test
    void registersVersionsAndValidatesEnvelopePayloads() {
        var reg = new SchemaEnvelopeRegistry();
        var v1 = reg.register("order.created", Set.of("orderId", "amount"));
        assertEquals(1, v1.version());

        var env = reg.wrapAndValidate("order.created", 1, Map.of("orderId", "o-1", "amount", 100));
        assertEquals("order.created", env.subject());
        assertEquals(1, env.schemaVersion());
    }

    @Test
    void checksBackwardCompatibility() {
        var reg = new SchemaEnvelopeRegistry();
        reg.register("user.signup", Set.of("id", "email"));
        assertTrue(reg.isBackwardCompatible("user.signup", Set.of("id")));
        assertFalse(reg.isBackwardCompatible("user.signup", Set.of("id", "email", "phone")));
    }

    @Test
    void rejectsMissingRequiredField() {
        var reg = new SchemaEnvelopeRegistry();
        reg.register("order.created", Set.of("orderId"));
        assertThrows(IllegalArgumentException.class,
                () -> reg.wrapAndValidate("order.created", 1, Map.of("other", "x")));
    }
}
