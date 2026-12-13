package com.msp.fmt.yamlmultidoc;

/**
 * Thrown when a YAML document has invalid syntax, an undefined alias, or an invalid merge key.
 */
public final class YamlMultiDocException extends RuntimeException {

    public YamlMultiDocException(String message) {
        super(message);
    }

    public YamlMultiDocException(String message, Throwable cause) {
        super(message, cause);
    }
}
