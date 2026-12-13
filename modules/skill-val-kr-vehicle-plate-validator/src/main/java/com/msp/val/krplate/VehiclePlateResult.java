package com.msp.val.krplate;

/**
 * Immutable validation and classification result for a South Korean vehicle license plate.
 */
public record VehiclePlateResult(
        boolean valid,
        String normalizedPlate,
        PlateFormat format,
        String region,
        int typeCode,
        String usageChar,
        String serialNumber,
        VehicleCategory vehicleCategory,
        UsageType usageType,
        boolean evEligible,
        String errorReason) {

    public static VehiclePlateResult invalid(String normalizedPlate, String errorReason) {
        return new VehiclePlateResult(
                false,
                normalizedPlate,
                PlateFormat.UNKNOWN,
                null,
                -1,
                null,
                null,
                VehicleCategory.UNKNOWN,
                UsageType.UNKNOWN,
                false,
                errorReason
        );
    }
}
