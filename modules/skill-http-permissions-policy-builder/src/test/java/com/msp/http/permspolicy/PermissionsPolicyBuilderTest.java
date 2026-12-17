package com.msp.http.permspolicy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PermissionsPolicyBuilderTest {

    @Test
    void buildsStructuredPermissionsPolicyHeader() {
        String header = new PermissionsPolicyBuilder()
                .deny("camera")
                .allowSelf("microphone")
                .allow("geolocation", true, "https://maps.example.com")
                .allowAll("fullscreen")
                .build();

        assertEquals("camera=(), microphone=(self), geolocation=(self \"https://maps.example.com\"), fullscreen=*", header);
    }

    @Test
    void parsesRoundTripHeader() {
        String raw = "camera=(), geolocation=(self \"https://maps.example.com\"), fullscreen=*";
        var parsed = PermissionsPolicyBuilder.parse(raw);
        assertEquals(raw, parsed.build());
        assertTrue(parsed.policies().get("fullscreen").wildcard());
        assertTrue(parsed.policies().get("geolocation").allowSelf());
    }

    @Test
    void rejectsInvalidFeatureOrOrigin() {
        assertThrows(IllegalArgumentException.class, () -> new PermissionsPolicyBuilder().deny("bad feature!"));
        assertThrows(IllegalArgumentException.class, () -> PermissionsPolicyBuilder.parse("camera=invalid"));
    }
}
