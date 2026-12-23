package com.msp.val.disposablemail;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Disposable/temporary email domain detector supporting built-in blocklist, custom domains, and subdomains.
 */
public final class DisposableEmailDomainGuard {

    private static final Set<String> BUILTIN_DOMAINS = Set.of(
            "mailinator.com", "guerrillamail.com", "10minutemail.com", "temp-mail.org",
            "yopmail.com", "throwawaymail.com", "trashmail.com", "sharklasers.com",
            "getnada.com", "dispostable.com", "maildrop.cc", "tempmail.plus"
    );

    private final Set<String> blockedDomains;

    public DisposableEmailDomainGuard(Set<String> extraBlockedDomains) {
        Set<String> all = new HashSet<>(BUILTIN_DOMAINS);
        if (extraBlockedDomains != null) {
            for (String d : extraBlockedDomains) {
                if (d != null && !d.isBlank()) {
                    all.add(d.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        this.blockedDomains = Set.copyOf(all);
    }

    public static DisposableEmailDomainGuard withDefaults() {
        return new DisposableEmailDomainGuard(Set.of());
    }

    public boolean isDisposable(String emailOrDomain) {
        if (emailOrDomain == null || emailOrDomain.isBlank()) return false;
        String norm = emailOrDomain.trim().toLowerCase(Locale.ROOT);
        int at = norm.lastIndexOf('@');
        String domain = (at >= 0) ? norm.substring(at + 1) : norm;
        if (domain.isEmpty()) return false;

        if (blockedDomains.contains(domain)) return true;
        int dot = domain.indexOf('.');
        while (dot > 0 && dot < domain.length() - 1) {
            domain = domain.substring(dot + 1);
            if (blockedDomains.contains(domain)) return true;
            dot = domain.indexOf('.');
        }
        return false;
    }
}
