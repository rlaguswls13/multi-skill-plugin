package com.msp.val.crlfguard;

import java.util.List;

/**
 * Exception thrown in strict validation mode when an HTTP header name or value contains
 * CRLF injection / response-splitting sequences or invalid header name characters.
 */
public class CrlfInjectionException extends IllegalArgumentException {

    private final List<CrlfFinding> findings;

    public CrlfInjectionException(String message, List<CrlfFinding> findings) {
        super(message);
        this.findings = findings == null ? List.of() : List.copyOf(findings);
    }

    public List<CrlfFinding> findings() {
        return findings;
    }
}
