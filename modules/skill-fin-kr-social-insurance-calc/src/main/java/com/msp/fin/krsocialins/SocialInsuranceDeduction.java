package com.msp.fin.krsocialins;

import java.util.Objects;

/**
 * Full breakdown of Korean 4대보험 payroll deductions for both employee and employer (KRW).
 */
public record SocialInsuranceDeduction(
        long monthlyTaxableWage,
        long pensionAppliedBase,
        InsuranceShare nationalPension,
        InsuranceShare healthInsurance,
        InsuranceShare longTermCare,
        InsuranceShare employmentInsurance,
        long totalEmployeeDeduction,
        long totalEmployerContribution,
        long totalCombined,
        long netAfterInsurance) {

    public SocialInsuranceDeduction {
        Objects.requireNonNull(nationalPension, "nationalPension must not be null");
        Objects.requireNonNull(healthInsurance, "healthInsurance must not be null");
        Objects.requireNonNull(longTermCare, "longTermCare must not be null");
        Objects.requireNonNull(employmentInsurance, "employmentInsurance must not be null");
    }
}
