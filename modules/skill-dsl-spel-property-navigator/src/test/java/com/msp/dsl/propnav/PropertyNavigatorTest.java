package com.msp.dsl.propnav;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PropertyNavigatorTest {

    record Address(String city, String zip) {}
    record Profile(String email, Address address) {}

    public static final class Account {
        private final String username;
        private final boolean active;
        private final Profile profile;

        public Account(String username, boolean active, Profile profile) {
            this.username = username;
            this.active = active;
            this.profile = profile;
        }

        public String getUsername() {
            return username;
        }

        public boolean isActive() {
            return active;
        }

        public Profile getProfile() {
            return profile;
        }
    }

    @Test
    void navigatesMixedMapListRecordAndJavaBeanGetters() {
        Account acc = new Account("alice", true, new Profile("alice@msp.io", new Address("Seoul", "06000")));
        Map<String, Object> root = Map.of("users", List.of(acc));

        assertEquals("Seoul", PropertyNavigator.get(root, "users[0].profile.address.city"));
        assertEquals(true, PropertyNavigator.get(root, "users[0].active"));
        assertEquals("alice", PropertyNavigator.findAs(root, "users[-1].username", String.class).orElseThrow());
    }

    @Test
    void handlesNullSafeNavigationAndDefaultFallback() {
        Account withoutProfile = new Account("bob", false, null);
        Map<String, Object> root = new HashMap<>();
        root.put("a", Map.of("b", List.of(withoutProfile)));

        assertNull(PropertyNavigator.get(root, "a.b[0].profile?.address?.city"));
        assertEquals(Optional.empty(), PropertyNavigator.find(root, "a.b[0].profile?.address.city"));
        assertEquals("UNKNOWN", PropertyNavigator.getOrDefault(root, "a.b[0].profile?.address?.city", "UNKNOWN"));
        assertEquals("FALLBACK", PropertyNavigator.getOrDefault(null, "?.a?.b", "FALLBACK"));
    }

    @Test
    void supportsJavaArraysAndBracketMapKeys() {
        Map<String, Object> root = Map.of(
                "matrix", new int[][]{{10, 20}, {30, 40}},
                "headers", Map.of("X-Request-Id", "req-999")
        );

        assertEquals(40, PropertyNavigator.get(root, "matrix[1][1]"));
        assertEquals("req-999", PropertyNavigator.get(root, "headers['X-Request-Id']"));
        assertNull(PropertyNavigator.get(root, "matrix?[5]?[0]"));
    }

    @Test
    void throwsOnStrictNullDereferenceAndOutOfBounds() {
        Account withoutProfile = new Account("bob", false, null);
        assertThrows(PropertyNavigationException.class,
                () -> PropertyNavigator.get(withoutProfile, "profile.address"));
        assertThrows(PropertyNavigationException.class,
                () -> PropertyNavigator.get(List.of("only-one"), "[3]"));
    }

    @Test
    void rejectsMalformedPathsAndUnsafeGetClass() {
        assertThrows(PropertyNavigationException.class, () -> PropertyNavigator.parse(""));
        assertThrows(PropertyNavigationException.class, () -> PropertyNavigator.parse(".leadingDot"));
        assertThrows(PropertyNavigationException.class, () -> PropertyNavigator.parse("a.b["));
        assertThrows(PropertyNavigationException.class,
                () -> PropertyNavigator.get(new Address("Seoul", "06000"), "class"));
        assertThrows(PropertyNavigationException.class,
                () -> PropertyNavigator.findAs(Map.of("n", 42), "n", String.class));
    }
}
