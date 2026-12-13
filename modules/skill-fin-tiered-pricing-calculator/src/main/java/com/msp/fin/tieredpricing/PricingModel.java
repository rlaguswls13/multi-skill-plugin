package com.msp.fin.tieredpricing;

/**
 * Supported SaaS / utility tiered pricing models.
 */
public enum PricingModel {
    /** 누진 과금 — each tier's unit price applies only to units falling within that tier. */
    GRADUATED,
    /** 볼륨 과금 — the tier matching total units determines the unit price applied to all units. */
    VOLUME,
    /** 계단식 정액 과금 — a single flat fee applies based on the tier matching total units. */
    STAIR_STEP
}
