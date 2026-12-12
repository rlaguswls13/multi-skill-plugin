package com.msp.time.awsschedule;

/**
 * Result of validating an AWS EventBridge schedule expression.
 */
public record ValidationResult(boolean valid, String errorMessage) {

    public static ValidationResult ok() {
        return new ValidationResult(true, null);
    }

    public static ValidationResult error(String message) {
        return new ValidationResult(false, message);
    }
}
