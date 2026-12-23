package com.msp.http.statuscat;

import java.util.Map;
import java.util.Optional;

/**
 * RFC 9110 HTTP status code metadata catalog providing standard reason phrases,
 * status classes, heuristic cacheability, and safe retryability flags.
 */
public final class Rfc9110StatusCodeCatalog {

    public enum StatusClass { INFORMATIONAL, SUCCESSFUL, REDIRECTION, CLIENT_ERROR, SERVER_ERROR, UNKNOWN }

    public record StatusInfo(int code, String reasonPhrase, StatusClass statusClass, boolean heuristicallyCacheable, boolean retryable) {}

    private static final Map<Integer, StatusInfo> CATALOG = Map.ofEntries(
            entry(100, "Continue", false, false),
            entry(101, "Switching Protocols", false, false),
            entry(103, "Early Hints", false, false),
            entry(200, "OK", true, false),
            entry(201, "Created", false, false),
            entry(202, "Accepted", false, false),
            entry(203, "Non-Authoritative Information", true, false),
            entry(204, "No Content", true, false),
            entry(206, "Partial Content", true, false),
            entry(300, "Multiple Choices", true, false),
            entry(301, "Moved Permanently", true, false),
            entry(302, "Found", false, false),
            entry(303, "See Other", false, false),
            entry(304, "Not Modified", false, false),
            entry(307, "Temporary Redirect", false, false),
            entry(308, "Permanent Redirect", true, false),
            entry(400, "Bad Request", false, false),
            entry(401, "Unauthorized", false, false),
            entry(403, "Forbidden", false, false),
            entry(404, "Not Found", true, false),
            entry(405, "Method Not Allowed", true, false),
            entry(408, "Request Timeout", false, true),
            entry(409, "Conflict", false, false),
            entry(410, "Gone", true, false),
            entry(412, "Precondition Failed", false, false),
            entry(413, "Content Too Large", false, false),
            entry(414, "URI Too Long", true, false),
            entry(415, "Unsupported Media Type", false, false),
            entry(422, "Unprocessable Content", false, false),
            entry(429, "Too Many Requests", false, true),
            entry(500, "Internal Server Error", false, false),
            entry(501, "Not Implemented", true, false),
            entry(502, "Bad Gateway", false, true),
            entry(503, "Service Unavailable", false, true),
            entry(504, "Gateway Timeout", false, true)
    );

    private Rfc9110StatusCodeCatalog() {
    }

    public static Optional<StatusInfo> lookup(int code) {
        return Optional.ofNullable(CATALOG.get(code));
    }

    public static StatusClass classify(int code) {
        if (code >= 100 && code <= 199) return StatusClass.INFORMATIONAL;
        if (code >= 200 && code <= 299) return StatusClass.SUCCESSFUL;
        if (code >= 300 && code <= 399) return StatusClass.REDIRECTION;
        if (code >= 400 && code <= 499) return StatusClass.CLIENT_ERROR;
        if (code >= 500 && code <= 599) return StatusClass.SERVER_ERROR;
        return StatusClass.UNKNOWN;
    }

    private static Map.Entry<Integer, StatusInfo> entry(int code, String phrase, boolean cacheable, boolean retryable) {
        return Map.entry(code, new StatusInfo(code, phrase, classify(code), cacheable, retryable));
    }
}
