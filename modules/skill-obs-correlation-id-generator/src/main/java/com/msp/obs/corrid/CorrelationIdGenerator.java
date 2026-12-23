package com.msp.obs.corrid;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Lightweight time-ordered Correlation ID generator and strict format validator.
 */
public final class CorrelationIdGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern VALID_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]{8,128}$");

    private final String prefix;

    public CorrelationIdGenerator(String prefix) {
        this.prefix = Objects.requireNonNull(prefix, "prefix must not be null");
        if (!prefix.matches("^[a-zA-Z0-9_-]{1,16}$")) {
            throw new IllegalArgumentException("Invalid prefix: " + prefix);
        }
    }

    public String generate() {
        long millis = Instant.now().toEpochMilli();
        byte[] rand = new byte[8];
        RANDOM.nextBytes(rand);
        return prefix + "-" + Long.toHexString(millis) + "-" + HexFormat.of().formatHex(rand);
    }

    public String getOrGenerate(String incomingHeader) {
        if (isValid(incomingHeader)) {
            return incomingHeader.trim();
        }
        return generate();
    }

    public static boolean isValid(String correlationId) {
        return correlationId != null && VALID_PATTERN.matcher(correlationId.trim()).matches();
    }
}
