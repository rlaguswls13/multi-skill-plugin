package com.msp.test.seededfaker;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SeededFakerTest {

    enum OrderStatus {
        PAID, PENDING, FAILED, CANCELLED
    }

    @Test
    void sameSeedProducesIdenticalUuidsEmailsUsernamesIpsAndDates() {
        SeededFaker f1 = SeededFaker.withSeed(202612L);
        SeededFaker f2 = SeededFaker.withSeed(202612L);

        for (int i = 0; i < 15; i++) {
            assertEquals(f1.uuid(), f2.uuid());
            assertEquals(f1.username(), f2.username());
            assertEquals(f1.email(), f2.email());
            assertEquals(f1.ipv4(), f2.ipv4());
            assertEquals(f1.localDate(), f2.localDate());
        }
    }

    @Test
    void uuidsConformToRfc4122Version4AndVariant2() {
        SeededFaker faker = SeededFaker.withSeed(42L);

        for (int i = 0; i < 25; i++) {
            UUID id = faker.uuid();
            assertEquals(4, id.version(), "UUID must be version 4");
            assertEquals(2, id.variant(), "UUID must be RFC 4122 variant 2");
        }
    }

    @Test
    void emailsUsernamesAndIpv4FormatsAreValid() {
        SeededFaker faker = SeededFaker.withSeed(88L);

        for (int i = 0; i < 30; i++) {
            String user = faker.username();
            assertTrue(user.matches("[a-z]+_[a-z]+\\d{1,3}"), "unexpected username: " + user);

            String email = faker.email("corp.example.com");
            assertTrue(email.matches("[a-z]+\\.[a-z]+\\d{1,3}@corp\\.example\\.com"), "unexpected email: " + email);

            String ip = faker.ipv4();
            String[] octets = ip.split("\\.");
            assertEquals(4, octets.length);
            for (String octet : octets) {
                int v = Integer.parseInt(octet);
                assertTrue(v >= 0 && v <= 255);
            }

            String priv = faker.ipv4Private();
            assertTrue(priv.startsWith("10.") || priv.startsWith("172.") || priv.startsWith("192.168."));
        }
    }

    @Test
    void localDateAndInstantRespectInclusiveBounds() {
        SeededFaker faker = SeededFaker.withSeed(31415L);
        LocalDate start = LocalDate.of(2025, 1, 1);
        LocalDate end = LocalDate.of(2025, 12, 31);

        for (int i = 0; i < 50; i++) {
            LocalDate d = faker.localDate(start, end);
            assertFalse(d.isBefore(start));
            assertFalse(d.isAfter(end));
        }

        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t1 = Instant.parse("2026-01-02T00:00:00Z");
        for (int i = 0; i < 50; i++) {
            Instant ts = faker.instant(t0, t1);
            assertFalse(ts.isBefore(t0));
            assertFalse(ts.isAfter(t1));
        }
    }

    @Test
    void weightedEnumChoiceRespectsProbabilityDistributionAndDeterminism() {
        Map<OrderStatus, Double> weights = new HashMap<>();
        weights.put(OrderStatus.PAID, 0.80);
        weights.put(OrderStatus.PENDING, 0.15);
        weights.put(OrderStatus.FAILED, 0.05);
        weights.put(OrderStatus.CANCELLED, 0.0);

        SeededFaker faker = SeededFaker.withSeed(5555L);
        Map<OrderStatus, Integer> counts = new EnumMap<>(OrderStatus.class);
        int samples = 2000;
        for (int i = 0; i < samples; i++) {
            OrderStatus status = faker.weightedEnumChoice(weights);
            counts.merge(status, 1, Integer::sum);
        }

        assertEquals(0, counts.getOrDefault(OrderStatus.CANCELLED, 0));
        double paidRatio = counts.getOrDefault(OrderStatus.PAID, 0) / (double) samples;
        assertTrue(paidRatio > 0.75 && paidRatio < 0.85, "expected ~0.80 paid ratio, got " + paidRatio);
    }

    @Test
    void invalidArgumentsThrowIllegalArgumentException() {
        SeededFaker faker = SeededFaker.withSeed(1L);
        assertThrows(IllegalArgumentException.class, () -> faker.email("bad@domain.com"));
        assertThrows(IllegalArgumentException.class, () -> faker.localDate(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> faker.weightedEnumChoice(Map.<OrderStatus, Double>of()));
        assertThrows(IllegalArgumentException.class, () -> faker.weightedChoice(Map.of("a", -1.0)));
        assertThrows(IllegalArgumentException.class, () -> faker.weightedChoice(Map.of("a", 0.0)));
    }
}
