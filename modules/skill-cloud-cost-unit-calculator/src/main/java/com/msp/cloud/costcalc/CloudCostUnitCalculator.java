package com.msp.cloud.costcalc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Cloud infrastructure unit cost estimator computing exact {@link BigDecimal} cost breakdowns
 * for vCPU-hours, GiB-memory-hours, storage GB-months, and network egress GB.
 */
public final class CloudCostUnitCalculator {

    public record RateCard(
            BigDecimal usdPerVcpuHour,
            BigDecimal usdPerGibHour,
            BigDecimal usdPerStorageGbMonth,
            BigDecimal usdPerEgressGb) {
        public RateCard {
            Objects.requireNonNull(usdPerVcpuHour, "usdPerVcpuHour cannot be null");
            Objects.requireNonNull(usdPerGibHour, "usdPerGibHour cannot be null");
            Objects.requireNonNull(usdPerStorageGbMonth, "usdPerStorageGbMonth cannot be null");
            Objects.requireNonNull(usdPerEgressGb, "usdPerEgressGb cannot be null");
        }
    }

    public record UsageSpec(
            double vcpus,
            double memoryGib,
            double activeHours,
            double storageGb,
            double egressGb) {
        public UsageSpec {
            if (vcpus < 0 || memoryGib < 0 || activeHours < 0 || storageGb < 0 || egressGb < 0) {
                throw new IllegalArgumentException("Usage metrics must be non-negative");
            }
        }
    }

    public record CostBreakdown(
            BigDecimal computeCost,
            BigDecimal memoryCost,
            BigDecimal storageCost,
            BigDecimal egressCost,
            BigDecimal totalCost) {}

    private CloudCostUnitCalculator() {}

    public static CostBreakdown estimate(UsageSpec usage, RateCard rates) {
        Objects.requireNonNull(usage, "usage cannot be null");
        Objects.requireNonNull(rates, "rates cannot be null");

        BigDecimal hrs = BigDecimal.valueOf(usage.activeHours());
        BigDecimal compute = rates.usdPerVcpuHour().multiply(BigDecimal.valueOf(usage.vcpus())).multiply(hrs).setScale(4, RoundingMode.HALF_UP);
        BigDecimal mem = rates.usdPerGibHour().multiply(BigDecimal.valueOf(usage.memoryGib())).multiply(hrs).setScale(4, RoundingMode.HALF_UP);
        BigDecimal storage = rates.usdPerStorageGbMonth().multiply(BigDecimal.valueOf(usage.storageGb())).setScale(4, RoundingMode.HALF_UP);
        BigDecimal egress = rates.usdPerEgressGb().multiply(BigDecimal.valueOf(usage.egressGb())).setScale(4, RoundingMode.HALF_UP);
        BigDecimal total = compute.add(mem).add(storage).add(egress).setScale(4, RoundingMode.HALF_UP);
        return new CostBreakdown(compute, mem, storage, egress, total);
    }
}
