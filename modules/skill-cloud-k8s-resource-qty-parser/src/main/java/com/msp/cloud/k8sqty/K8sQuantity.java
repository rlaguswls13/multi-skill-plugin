package com.msp.cloud.k8sqty;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable Kubernetes resource quantity supporting exact parsing, comparison,
 * arithmetic, and canonical formatting for CPU (cores / millicores) and Memory (bytes / BinarySI / DecimalSI).
 *
 * <p>Supported suffixes follow the Kubernetes {@code resource.Quantity} grammar:
 * <ul>
 *   <li>BinarySI: {@code Ki} (2^10), {@code Mi} (2^20), {@code Gi} (2^30), {@code Ti} (2^40), {@code Pi} (2^50), {@code Ei} (2^60)</li>
 *   <li>DecimalSI: {@code n} (10^-9), {@code u} (10^-6), {@code m} (10^-3), {@code k} (10^3), {@code M} (10^6), {@code G} (10^9), {@code T} (10^12), {@code P} (10^15), {@code E} (10^18)</li>
 *   <li>DecimalExponent: {@code e} / {@code E} scientific notation (e.g., {@code 1e3}, {@code 5e-3})</li>
 * </ul>
 */
public final class K8sQuantity implements Comparable<K8sQuantity> {

    private static final Pattern QUANTITY_PATTERN = Pattern.compile(
            "^([+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+))(?:([eE][+-]?\\d+)|(Ki|Mi|Gi|Ti|Pi|Ei|[numkMGTPE]))?$"
    );

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final BigInteger KI = BigInteger.valueOf(1024);
    private static final BigInteger MI = KI.pow(2);
    private static final BigInteger GI = KI.pow(3);
    private static final BigInteger TI = KI.pow(4);
    private static final BigInteger PI = KI.pow(5);
    private static final BigInteger EI = KI.pow(6);

    private static final Map<String, BigDecimal> BINARY_MULTIPLIERS = Map.of(
            "Ki", new BigDecimal(KI),
            "Mi", new BigDecimal(MI),
            "Gi", new BigDecimal(GI),
            "Ti", new BigDecimal(TI),
            "Pi", new BigDecimal(PI),
            "Ei", new BigDecimal(EI)
    );

    private static final Map<String, Integer> DECIMAL_EXPONENTS = Map.ofEntries(
            Map.entry("n", -9),
            Map.entry("u", -6),
            Map.entry("m", -3),
            Map.entry("", 0),
            Map.entry("k", 3),
            Map.entry("M", 6),
            Map.entry("G", 9),
            Map.entry("T", 12),
            Map.entry("P", 15),
            Map.entry("E", 18)
    );

    private static final String[] BINARY_SUFFIXES = {"Ei", "Pi", "Ti", "Gi", "Mi", "Ki"};
    private static final BigInteger[] BINARY_FACTORS = {EI, PI, TI, GI, MI, KI};

    private static final String[] DECIMAL_SUFFIXES = {"E", "P", "T", "G", "M", "k"};
    private static final BigInteger[] DECIMAL_FACTORS = {
            BigInteger.TEN.pow(18),
            BigInteger.TEN.pow(15),
            BigInteger.TEN.pow(12),
            BigInteger.TEN.pow(9),
            BigInteger.TEN.pow(6),
            BigInteger.TEN.pow(3)
    };

    public static final K8sQuantity ZERO = new K8sQuantity(BigDecimal.ZERO, QuantityFormat.DECIMAL_SI);

    private final BigDecimal baseValue;
    private final QuantityFormat format;

    private K8sQuantity(BigDecimal baseValue, QuantityFormat format) {
        this.baseValue = stripTrailingZerosSafe(baseValue);
        this.format = Objects.requireNonNull(format, "format must not be null");
    }

    /**
     * Parses a Kubernetes quantity string such as {@code "500m"}, {@code "2"},
     * {@code "128Mi"}, {@code "2Gi"}, {@code "1.5G"}, {@code "1000Ki"}, or {@code "1e6"}.
     */
    public static K8sQuantity parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Quantity string must not be null or blank");
        }
        String trimmed = raw.trim();
        Matcher matcher = QUANTITY_PATTERN.matcher(trimmed);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid Kubernetes quantity: '" + raw + "'");
        }

        String numberPart = matcher.group(1);
        String expPart = matcher.group(2);
        String suffixPart = matcher.group(3);

        if (expPart != null) {
            BigDecimal val = new BigDecimal(numberPart + expPart);
            return new K8sQuantity(val, QuantityFormat.DECIMAL_EXPONENT);
        }

        BigDecimal mantissa = new BigDecimal(numberPart);
        if (suffixPart == null || suffixPart.isEmpty()) {
            return new K8sQuantity(mantissa, QuantityFormat.DECIMAL_SI);
        }

        if (BINARY_MULTIPLIERS.containsKey(suffixPart)) {
            return new K8sQuantity(mantissa.multiply(BINARY_MULTIPLIERS.get(suffixPart)), QuantityFormat.BINARY_SI);
        }

        Integer exponent = DECIMAL_EXPONENTS.get(suffixPart);
        if (exponent != null) {
            return new K8sQuantity(mantissa.scaleByPowerOfTen(exponent), QuantityFormat.DECIMAL_SI);
        }

        throw new IllegalArgumentException("Unsupported Kubernetes quantity suffix '" + suffixPart + "' in '" + raw + "'");
    }

    public static K8sQuantity ofMillicores(long millicores) {
        return new K8sQuantity(BigDecimal.valueOf(millicores, 3), QuantityFormat.DECIMAL_SI);
    }

    public static K8sQuantity ofCores(BigDecimal cores) {
        Objects.requireNonNull(cores, "cores must not be null");
        return new K8sQuantity(cores, QuantityFormat.DECIMAL_SI);
    }

    public static K8sQuantity ofBytes(long bytes) {
        return new K8sQuantity(BigDecimal.valueOf(bytes), QuantityFormat.BINARY_SI);
    }

    public static K8sQuantity ofBytes(BigInteger bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        return new K8sQuantity(new BigDecimal(bytes), QuantityFormat.BINARY_SI);
    }

    public static K8sQuantity ofMebibytes(long mib) {
        return new K8sQuantity(new BigDecimal(MI.multiply(BigInteger.valueOf(mib))), QuantityFormat.BINARY_SI);
    }

    public static K8sQuantity ofGibibytes(long gib) {
        return new K8sQuantity(new BigDecimal(GI.multiply(BigInteger.valueOf(gib))), QuantityFormat.BINARY_SI);
    }

    public static K8sQuantity sum(Collection<K8sQuantity> quantities) {
        Objects.requireNonNull(quantities, "quantities must not be null");
        K8sQuantity acc = ZERO;
        QuantityFormat preferred = null;
        for (K8sQuantity q : quantities) {
            Objects.requireNonNull(q, "quantity element must not be null");
            if (preferred == null) {
                preferred = q.format;
            }
            acc = acc.add(q);
        }
        return preferred == null ? ZERO : new K8sQuantity(acc.baseValue, preferred);
    }

    /**
     * Exact value in base units (cores for CPU, bytes for memory).
     */
    public BigDecimal toBaseUnits() {
        return baseValue;
    }

    /**
     * Value in millicores / milli-units (baseValue * 1000), rounded half-up if sub-milli precision exists.
     */
    public BigInteger toMillicores() {
        return baseValue.multiply(THOUSAND).setScale(0, RoundingMode.HALF_UP).toBigInteger();
    }

    /**
     * Value in bytes (baseValue), rounded half-up if fractional.
     */
    public BigInteger toBytes() {
        return baseValue.setScale(0, RoundingMode.HALF_UP).toBigInteger();
    }

    /**
     * Exact value in integer bytes; throws {@link ArithmeticException} if value has a fractional part.
     */
    public BigInteger toBytesExact() {
        return baseValue.toBigIntegerExact();
    }

    public QuantityFormat format() {
        return format;
    }

    public boolean isZero() {
        return baseValue.compareTo(BigDecimal.ZERO) == 0;
    }

    public boolean isNegative() {
        return baseValue.compareTo(BigDecimal.ZERO) < 0;
    }

    public K8sQuantity add(K8sQuantity other) {
        Objects.requireNonNull(other, "other must not be null");
        QuantityFormat resultFormat = (this.format == QuantityFormat.BINARY_SI || other.format == QuantityFormat.BINARY_SI)
                ? QuantityFormat.BINARY_SI
                : QuantityFormat.DECIMAL_SI;
        return new K8sQuantity(this.baseValue.add(other.baseValue), resultFormat);
    }

    public K8sQuantity subtract(K8sQuantity other) {
        Objects.requireNonNull(other, "other must not be null");
        QuantityFormat resultFormat = (this.format == QuantityFormat.BINARY_SI || other.format == QuantityFormat.BINARY_SI)
                ? QuantityFormat.BINARY_SI
                : QuantityFormat.DECIMAL_SI;
        return new K8sQuantity(this.baseValue.subtract(other.baseValue), resultFormat);
    }

    public K8sQuantity multiply(long factor) {
        return new K8sQuantity(this.baseValue.multiply(BigDecimal.valueOf(factor)), this.format);
    }

    public K8sQuantity multiply(BigDecimal factor) {
        Objects.requireNonNull(factor, "factor must not be null");
        return new K8sQuantity(this.baseValue.multiply(factor), this.format);
    }

    public boolean isGreaterThan(K8sQuantity other) {
        return compareTo(other) > 0;
    }

    public boolean isLessThan(K8sQuantity other) {
        return compareTo(other) < 0;
    }

    /**
     * Formats using the most compact exact Kubernetes representation for this quantity's format.
     */
    public String toCanonicalString() {
        if (isZero()) {
            return "0";
        }
        if (format == QuantityFormat.BINARY_SI) {
            return formatBinary();
        }
        return formatDecimal();
    }

    /**
     * Formats using the largest exact BinarySI suffix ({@code Ei}, {@code Pi}, {@code Ti}, {@code Gi}, {@code Mi}, {@code Ki})
     * when evenly divisible; otherwise falls back to exact integer bytes or decimal.
     */
    public String formatBinary() {
        if (isZero()) {
            return "0";
        }
        try {
            BigInteger bytes = baseValue.toBigIntegerExact();
            BigInteger abs = bytes.abs();
            for (int i = 0; i < BINARY_FACTORS.length; i++) {
                BigInteger[] divRem = abs.divideAndRemainder(BINARY_FACTORS[i]);
                if (divRem[1].signum() == 0 && divRem[0].signum() > 0) {
                    return (bytes.signum() < 0 ? "-" : "") + divRem[0] + BINARY_SUFFIXES[i];
                }
            }
            return bytes.toString();
        } catch (ArithmeticException ex) {
            return formatDecimal();
        }
    }

    /**
     * Formats using DecimalSI suffixes ({@code E}, {@code P}, {@code T}, {@code G}, {@code M}, {@code k}, or {@code m} for sub-unit CPU).
     */
    public String formatDecimal() {
        if (isZero()) {
            return "0";
        }
        BigDecimal abs = baseValue.abs();
        if (abs.compareTo(BigDecimal.ONE) < 0 || baseValue.scale() > 0) {
            BigDecimal millis = baseValue.multiply(THOUSAND);
            if (millis.stripTrailingZeros().scale() <= 0) {
                return millis.toBigIntegerExact() + "m";
            }
            return baseValue.toPlainString();
        }
        BigInteger intVal = baseValue.toBigIntegerExact();
        BigInteger absInt = intVal.abs();
        for (int i = 0; i < DECIMAL_FACTORS.length; i++) {
            BigInteger[] divRem = absInt.divideAndRemainder(DECIMAL_FACTORS[i]);
            if (divRem[1].signum() == 0 && divRem[0].signum() > 0) {
                return (intVal.signum() < 0 ? "-" : "") + divRem[0] + DECIMAL_SUFFIXES[i];
            }
        }
        return intVal.toString();
    }

    /**
     * Formats explicitly in millicores (e.g. {@code 1500m}, {@code 250m}).
     */
    public String formatMillicores() {
        return toMillicores() + "m";
    }

    @Override
    public int compareTo(K8sQuantity other) {
        Objects.requireNonNull(other, "other must not be null");
        return this.baseValue.compareTo(other.baseValue);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof K8sQuantity other)) return false;
        return this.baseValue.compareTo(other.baseValue) == 0;
    }

    @Override
    public int hashCode() {
        return baseValue.hashCode();
    }

    @Override
    public String toString() {
        return toCanonicalString();
    }

    private static BigDecimal stripTrailingZerosSafe(BigDecimal value) {
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0);
        }
        return stripped;
    }
}
