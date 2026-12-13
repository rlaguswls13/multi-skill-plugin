package com.msp.obs.piimasker;

/**
 * Built-in sensitive PII categories supported by {@link LogPiiAutoMasker}.
 */
public enum PiiType {
    JWT,
    BEARER_TOKEN,
    API_KEY,
    CREDIT_CARD,
    KOREAN_RRN,
    EMAIL,
    KOREAN_PHONE
}
