package com.msp.fin.fxtriang;

/**
 * Pricing side for FX conversion.
 */
public enum FxSide {
    /** Mid-market rate. */
    MID,
    /** Bid rate (mid minus half-spread). */
    BID,
    /** Ask rate (mid plus half-spread). */
    ASK
}
