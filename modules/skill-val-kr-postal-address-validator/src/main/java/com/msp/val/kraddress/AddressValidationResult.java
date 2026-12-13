package com.msp.val.kraddress;

import java.util.List;
import java.util.Objects;

/**
 * Result of validating and normalizing a Korean road-name or jibun address.
 */
public record AddressValidationResult(
        boolean valid,
        AddressType addressType,
        KoreanRegion region,
        String normalizedAddress,
        List<String> errors) {

    public AddressValidationResult {
        Objects.requireNonNull(addressType, "addressType must not be null");
        Objects.requireNonNull(errors, "errors must not be null");
        errors = List.copyOf(errors);
    }
}
