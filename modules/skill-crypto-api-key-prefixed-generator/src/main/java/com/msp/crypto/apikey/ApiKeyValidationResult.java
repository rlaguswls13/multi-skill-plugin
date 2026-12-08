package com.msp.crypto.apikey;

/**
 * Detailed outcome of offline API key validation.
 */
public record ApiKeyValidationResult(boolean valid, String prefix, String reason) {

    public static ApiKeyValidationResult ok(String prefix) {
        return new ApiKeyValidationResult(true, prefix, "OK");
    }

    public static ApiKeyValidationResult fail(String prefix, String reason) {
        return new ApiKeyValidationResult(false, prefix, reason);
    }
}
