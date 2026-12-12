package com.msp.test.krfaker;

/**
 * Composite realistic Korean test persona record.
 */
public record KoreanPerson(
        String fullName,
        String familyName,
        String givenName,
        String phoneNumber,
        KoreanAddress address,
        String companyName,
        String businessRegistrationNumber
) {
}
