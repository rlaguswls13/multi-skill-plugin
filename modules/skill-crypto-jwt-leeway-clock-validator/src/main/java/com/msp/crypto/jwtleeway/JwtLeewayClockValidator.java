package com.msp.crypto.jwtleeway;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Validates JWT temporal claims ({@code exp}, {@code nbf}, {@code iat}) with configurable
 * clock-skew leeway, optional max token age, and injectable {@link Clock}.
 */
public final class JwtLeewayClockValidator {

    public record TemporalClaims(Long expEpochSec, Long nbfEpochSec, Long iatEpochSec) {}

    public record ValidationResult(boolean valid, List<String> violations) {
        public ValidationResult {
            violations = List.copyOf(violations);
        }
    }

    private final Clock clock;
    private final long leewaySeconds;
    private final Long maxAgeSeconds;
    private final boolean requireExp;

    public JwtLeewayClockValidator(Clock clock, Duration leeway, Duration maxAge, boolean requireExp) {
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(leeway, "leeway");
        if (leeway.isNegative()) {
            throw new IllegalArgumentException("leeway must not be negative");
        }
        this.leewaySeconds = leeway.getSeconds();
        if (maxAge != null && (maxAge.isNegative() || maxAge.isZero())) {
            throw new IllegalArgumentException("maxAge must be positive");
        }
        this.maxAgeSeconds = maxAge != null ? maxAge.getSeconds() : null;
        this.requireExp = requireExp;
    }

    public static JwtLeewayClockValidator withLeeway(Duration leeway) {
        return new JwtLeewayClockValidator(Clock.systemUTC(), leeway, null, true);
    }

    public ValidationResult validate(TemporalClaims claims) {
        Objects.requireNonNull(claims, "claims");
        long now = Instant.now(clock).getEpochSecond();
        List<String> violations = new ArrayList<>();

        if (claims.expEpochSec() == null) {
            if (requireExp) {
                violations.add("Missing required 'exp' claim");
            }
        } else if (now - leewaySeconds >= claims.expEpochSec()) {
            violations.add("Token expired at " + claims.expEpochSec() + " (now=" + now + ", leeway=" + leewaySeconds + "s)");
        }

        if (claims.nbfEpochSec() != null && now + leewaySeconds < claims.nbfEpochSec()) {
            violations.add("Token not valid before " + claims.nbfEpochSec() + " (now=" + now + ", leeway=" + leewaySeconds + "s)");
        }

        if (claims.iatEpochSec() != null) {
            if (claims.iatEpochSec() > now + leewaySeconds) {
                violations.add("Token 'iat' is in the future: " + claims.iatEpochSec() + " (now=" + now + ")");
            }
            if (maxAgeSeconds != null && (now - claims.iatEpochSec()) > (maxAgeSeconds + leewaySeconds)) {
                violations.add("Token exceeds max age of " + maxAgeSeconds + "s");
            }
        }

        return new ValidationResult(violations.isEmpty(), violations);
    }
}
