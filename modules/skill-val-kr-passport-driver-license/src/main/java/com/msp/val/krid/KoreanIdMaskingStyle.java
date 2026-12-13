package com.msp.val.krid;

/**
 * Configurable PII masking styles for Korean passport and driver's license numbers.
 */
public enum KoreanIdMaskingStyle {
    /**
     * Standard masking: Passport keeps first 3 chars ({@code M12******});
     * Driver's license keeps region and year ({@code 11-23-******-**}).
     */
    STANDARD,

    /**
     * Strict masking: Passport keeps only type prefix ({@code M********});
     * Driver's license masks all segments ({@code **-**-******-**}).
     */
    STRICT,

    /**
     * Keep-ends masking: Passport keeps first 2 and last 2 chars ({@code M1*****67});
     * Driver's license keeps region and last 2 serial digits ({@code 11-**-****56-**}).
     */
    KEEP_ENDS
}
