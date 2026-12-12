package com.msp.val.aclbitmask;

import java.util.ArrayList;
import java.util.List;

/**
 * Standard POSIX/resource permission bitmask constants and helpers.
 */
public final class AclPermission {

    public static final int NONE = 0;
    public static final int READ = 1;       // 0b00001
    public static final int WRITE = 2;      // 0b00010
    public static final int DELETE = 4;     // 0b00100
    public static final int ADMIN = 8;      // 0b01000
    public static final int SHARE = 16;     // 0b10000
    public static final int ALL = READ | WRITE | DELETE | ADMIN | SHARE; // 31

    private AclPermission() {
    }

    public static int combine(int... masks) {
        if (masks == null) {
            return NONE;
        }
        int combined = NONE;
        for (int mask : masks) {
            validateMask(mask, "mask");
            combined |= mask;
        }
        return combined;
    }

    public static boolean hasAll(int grantedMask, int requiredMask) {
        validateMask(grantedMask, "grantedMask");
        validateMask(requiredMask, "requiredMask");
        return (grantedMask & requiredMask) == requiredMask;
    }

    public static boolean hasAny(int grantedMask, int requiredMask) {
        validateMask(grantedMask, "grantedMask");
        validateMask(requiredMask, "requiredMask");
        return (grantedMask & requiredMask) != 0;
    }

    public static List<String> describe(int mask) {
        validateMask(mask, "mask");
        List<String> names = new ArrayList<>(5);
        if ((mask & READ) != 0) names.add("READ");
        if ((mask & WRITE) != 0) names.add("WRITE");
        if ((mask & DELETE) != 0) names.add("DELETE");
        if ((mask & ADMIN) != 0) names.add("ADMIN");
        if ((mask & SHARE) != 0) names.add("SHARE");
        return List.copyOf(names);
    }

    /**
     * Formats a bitmask as a 5-character symbolic string ({@code rwdas}), e.g. {@code rw---}.
     */
    public static String toSymbolic(int mask) {
        validateMask(mask, "mask");
        return new String(new char[]{
                (mask & READ) != 0 ? 'r' : '-',
                (mask & WRITE) != 0 ? 'w' : '-',
                (mask & DELETE) != 0 ? 'd' : '-',
                (mask & ADMIN) != 0 ? 'a' : '-',
                (mask & SHARE) != 0 ? 's' : '-'
        });
    }

    static int validateMask(int mask, String fieldName) {
        if (mask < 0 || (mask & ~ALL) != 0) {
            throw new IllegalArgumentException(
                    fieldName + " contains invalid permission bits: " + mask + " (valid range 0.." + ALL + ")");
        }
        return mask;
    }
}
