package com.msp.cloud.layeredconfig;

/**
 * Thrown when a raw configuration value cannot be converted to the requested target type.
 */
public class ConfigConversionException extends RuntimeException {

    private final String key;
    private final String rawValue;
    private final ConfigLayer sourceLayer;
    private final String targetType;

    public ConfigConversionException(String key, String rawValue, ConfigLayer sourceLayer, String targetType, Throwable cause) {
        super("Failed to convert config key '" + key + "' (value='" + rawValue + "', layer=" + sourceLayer + ") to " + targetType, cause);
        this.key = key;
        this.rawValue = rawValue;
        this.sourceLayer = sourceLayer;
        this.targetType = targetType;
    }

    public String key() {
        return key;
    }

    public String rawValue() {
        return rawValue;
    }

    public ConfigLayer sourceLayer() {
        return sourceLayer;
    }

    public String targetType() {
        return targetType;
    }
}
