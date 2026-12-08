package com.msp.conc.fencinglock;

/**
 * Thrown by {@link FencingTokenGuard#requireValidAndAdvance(String, long)} when a presented
 * fencing token is less than or equal to the highest token already accepted for the resource key.
 */
public final class StaleFencingTokenException extends RuntimeException {

    private final String key;
    private final long presentedToken;
    private final long highestSeenToken;

    public StaleFencingTokenException(String key, long presentedToken, long highestSeenToken) {
        super("Stale fencing token for key '" + key + "': presented=" + presentedToken
                + ", highestSeen=" + highestSeenToken);
        this.key = key;
        this.presentedToken = presentedToken;
        this.highestSeenToken = highestSeenToken;
    }

    public String key() {
        return key;
    }

    public long presentedToken() {
        return presentedToken;
    }

    public long highestSeenToken() {
        return highestSeenToken;
    }
}
