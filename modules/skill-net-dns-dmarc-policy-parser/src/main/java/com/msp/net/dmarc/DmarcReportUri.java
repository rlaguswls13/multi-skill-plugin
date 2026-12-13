package com.msp.net.dmarc;

import java.util.Objects;

/**
 * Parsed DMARC report destination URI ({@code rua=} / {@code ruf=}), including optional RFC 7489 §6.4 size limit.
 */
public record DmarcReportUri(
        String uri,
        String scheme,
        String address,
        Long maxSizeBytes,
        String rawToken
) {
    public DmarcReportUri {
        Objects.requireNonNull(uri, "uri must not be null");
        Objects.requireNonNull(scheme, "scheme must not be null");
        Objects.requireNonNull(address, "address must not be null");
        Objects.requireNonNull(rawToken, "rawToken must not be null");
    }
}
