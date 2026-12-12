package com.msp.cloud.rollout;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GradualRolloutHasherTest {

    @Test
    void bucketIsDeterministicForSha256AndMurmur3() {
        GradualRolloutHasher shaA = GradualRolloutHasher.sha256();
        GradualRolloutHasher shaB = GradualRolloutHasher.of(HashAlgorithm.SHA_256);
        GradualRolloutHasher murmurA = GradualRolloutHasher.murmur3();
        GradualRolloutHasher murmurB = GradualRolloutHasher.of(HashAlgorithm.MURMUR3_32);

        int b1 = shaA.bucket("checkout-v2", "user-42");
        assertEquals(b1, shaB.bucket("checkout-v2", "user-42"));
        assertTrue(b1 >= 0 && b1 < GradualRolloutHasher.TOTAL_BUCKETS);

        int m1 = murmurA.bucket("checkout-v2", "user-42");
        assertEquals(m1, murmurB.bucket("checkout-v2", "user-42"));
        assertTrue(m1 >= 0 && m1 < GradualRolloutHasher.TOTAL_BUCKETS);
    }

    @Test
    void gradualRolloutIsStrictlyMonotonic() {
        GradualRolloutHasher hasher = GradualRolloutHasher.murmur3();
        double[] stages = {1.0, 5.0, 10.0, 25.0, 50.0, 75.0, 100.0};

        for (int i = 0; i < 1000; i++) {
            String userId = "user-" + i;
            boolean everIncluded = false;
            for (double pct : stages) {
                boolean included = hasher.isInRollout("exp-search-rank", userId, pct);
                if (everIncluded) {
                    assertTrue(included, "User " + userId + " dropped at stage " + pct);
                }
                if (included) {
                    everIncluded = true;
                }
            }
            assertTrue(everIncluded, "User must be included at 100%");
        }
    }

    @Test
    void boundaryPercentagesAndDecisionDiagnostics() {
        GradualRolloutHasher hasher = GradualRolloutHasher.sha256();
        for (int i = 0; i < 200; i++) {
            String uid = "u-" + i;
            assertFalse(hasher.isInRollout("exp-bound", uid, 0.0));
            assertTrue(hasher.isInRollout("exp-bound", uid, 100.0));
        }

        RolloutDecision decision = hasher.evaluateRollout("exp-bound", "u-1", 50.25);
        assertEquals(5025, decision.thresholdBasisPoints());
        assertEquals(decision.bucket() < 5025, decision.included());
        assertEquals(decision.bucket() / 100.0, decision.bucketPercent(), 0.0001);
    }

    @Test
    void uniformDistributionAcrossLargePopulation() {
        for (GradualRolloutHasher hasher : List.of(GradualRolloutHasher.sha256(), GradualRolloutHasher.murmur3())) {
            int included = 0;
            int total = 10_000;
            for (int i = 0; i < total; i++) {
                if (hasher.isInRollout("pricing-banner", "customer-" + i, 25.0)) {
                    included++;
                }
            }
            double ratio = (included * 100.0) / total;
            assertTrue(ratio >= 22.0 && ratio <= 28.0,
                    hasher.algorithm() + " ratio out of expected range: " + ratio + "%");
        }
    }

    @Test
    void experimentKeysAndSaltsProduceIndependentBuckets() {
        GradualRolloutHasher hasher = GradualRolloutHasher.sha256();
        GradualRolloutHasher salted = GradualRolloutHasher.of(HashAlgorithm.SHA_256, "2026-q4");

        int sameCount = 0;
        for (int i = 0; i < 500; i++) {
            String user = "user-" + i;
            if (hasher.bucket("exp-A", user) == hasher.bucket("exp-B", user)) {
                sameCount++;
            }
        }
        assertTrue(sameCount < 5, "Different experiments should not collide heavily");
        assertNotEquals(hasher.bucket("exp-A", "user-1"), salted.bucket("exp-A", "user-1"));
    }

    @Test
    void multiVariantAbcSplitAndPartialAllocation() {
        GradualRolloutHasher hasher = GradualRolloutHasher.sha256();
        Map<String, Double> split = new LinkedHashMap<>();
        split.put("control", 50.0);
        split.put("variant-a", 30.0);
        split.put("variant-b", 20.0);

        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < 10_000; i++) {
            String assigned = hasher.assignVariantByPercent("ab-homepage", "u-" + i, split).orElseThrow();
            counts.merge(assigned, 1, Integer::sum);
        }
        assertEquals(10_000, counts.values().stream().mapToInt(Integer::intValue).sum());
        assertTrue(counts.get("control") > 4600 && counts.get("control") < 5400);
        assertTrue(counts.get("variant-a") > 2600 && counts.get("variant-a") < 3400);
        assertTrue(counts.get("variant-b") > 1600 && counts.get("variant-b") < 2400);

        // Partial allocation (only 30% allocated -> ~70% unassigned)
        List<VariantWeight> partial = List.of(
                VariantWeight.ofPercent("canary-a", 15.0),
                VariantWeight.ofPercent("canary-b", 15.0));
        int unassigned = 0;
        for (int i = 0; i < 1000; i++) {
            Optional<String> assigned = hasher.assignVariant("partial-exp", "u-" + i, partial);
            if (assigned.isEmpty()) {
                unassigned++;
            }
        }
        assertTrue(unassigned > 600 && unassigned < 800);
    }

    @Test
    void rejectsInvalidInputs() {
        GradualRolloutHasher hasher = GradualRolloutHasher.sha256();
        assertThrows(IllegalArgumentException.class, () -> hasher.bucket("", "u-1"));
        assertThrows(IllegalArgumentException.class, () -> hasher.bucket("exp", "   "));
        assertThrows(IllegalArgumentException.class, () -> hasher.isInRollout("exp", "u-1", -0.1));
        assertThrows(IllegalArgumentException.class, () -> hasher.isInRollout("exp", "u-1", 100.01));
        assertThrows(IllegalArgumentException.class, () -> hasher.isInRollout("exp", "u-1", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> hasher.assignVariant("exp", "u-1", List.of()));
        assertThrows(IllegalArgumentException.class, () -> hasher.assignVariant("exp", "u-1", List.of(
                new VariantWeight("a", 6000),
                new VariantWeight("b", 5000))));
        assertThrows(IllegalArgumentException.class, () -> hasher.assignVariant("exp", "u-1", List.of(
                new VariantWeight("dup", 1000),
                new VariantWeight("dup", 1000))));
    }
}
