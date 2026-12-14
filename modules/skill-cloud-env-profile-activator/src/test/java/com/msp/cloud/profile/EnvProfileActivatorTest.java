package com.msp.cloud.profile;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EnvProfileActivatorTest {

    @Test
    void evaluatesComplexBooleanProfileExpressions() {
        assertTrue(EnvProfileActivator.matches("!local & (prod | stage)", Set.of("prod", "aws")));
        assertFalse(EnvProfileActivator.matches("!local & (prod | stage)", Set.of("local", "prod")));
        assertFalse(EnvProfileActivator.matches("!local & (prod | stage)", Set.of("dev")));
    }

    @Test
    void isCaseInsensitiveOnProfileNames() {
        assertTrue(EnvProfileActivator.matches("PROD & AWS", Set.of("prod", "aws")));
    }

    @Test
    void rejectsBlankOrMalformedExpression() {
        assertThrows(IllegalArgumentException.class, () -> EnvProfileActivator.matches("", Set.of("prod")));
        assertThrows(IllegalArgumentException.class, () -> EnvProfileActivator.matches("(prod", Set.of("prod")));
    }
}
