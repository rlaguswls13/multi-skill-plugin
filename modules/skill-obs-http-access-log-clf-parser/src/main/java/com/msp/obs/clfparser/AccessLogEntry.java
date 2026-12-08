package com.msp.obs.clfparser;

import java.time.OffsetDateTime;

/**
 * Parsed Apache/Nginx Common Log Format (CLF) or Combined Log Format entry.
 * <p>
 * Placeholder {@code "-"} fields for {@code ident}, {@code authUser}, {@code referer},
 * and {@code userAgent} are normalized to {@code null}; {@code "-"} for {@code bytesSent}
 * is normalized to {@code 0L}.
 */
public record AccessLogEntry(
        String clientIp,
        String ident,
        String authUser,
        OffsetDateTime timestamp,
        String rawTimestamp,
        String method,
        String path,
        String protocol,
        int statusCode,
        long bytesSent,
        String referer,
        String userAgent,
        LogFormat format
) {
}
