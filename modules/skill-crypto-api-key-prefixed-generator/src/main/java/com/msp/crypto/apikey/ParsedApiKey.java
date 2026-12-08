package com.msp.crypto.apikey;

/**
 * Parsed structural components of a prefixed API key ({@code <prefix>_<payload>_<checksum>}).
 */
public record ParsedApiKey(String prefix, String payload, String checksum, String rawKey) {
}
