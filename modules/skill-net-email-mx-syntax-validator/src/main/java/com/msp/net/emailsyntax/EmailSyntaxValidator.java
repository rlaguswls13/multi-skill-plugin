package com.msp.net.emailsyntax;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * RFC 5321/5322 email syntax validator, canonicalizer, disposable-domain checker,
 * and MX record preference sorter (Pure Java 21).
 */
public final class EmailSyntaxValidator {

    private static final Pattern LOCAL_PATTERN = Pattern.compile("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+$");
    private static final Pattern LABEL_PATTERN = Pattern.compile("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$");
    private static final Set<String> DEFAULT_DISPOSABLE = Set.of(
            "mailinator.com", "guerrillamail.com", "10minutemail.com", "tempmail.com", "yopmail.com"
    );

    public record ValidationResult(boolean valid, String localPart, String domain,
                                   boolean disposable, String reason) {
    }

    public record MxRecord(int preference, String exchange) {
        public MxRecord {
            if (preference < 0 || preference > 65535) throw new IllegalArgumentException("preference out of range");
            Objects.requireNonNull(exchange, "exchange");
        }
    }

    private EmailSyntaxValidator() {
    }

    public static ValidationResult validate(String email) {
        return validate(email, DEFAULT_DISPOSABLE);
    }

    public static ValidationResult validate(String email, Set<String> disposableDomains) {
        if (email == null || email.isBlank()) {
            return new ValidationResult(false, "", "", false, "Email is empty");
        }
        String trimmed = email.trim();
        if (trimmed.length() > 254) {
            return new ValidationResult(false, "", "", false, "Email exceeds 254 characters");
        }
        int at = trimmed.indexOf('@');
        if (at <= 0 || at != trimmed.lastIndexOf('@') || at == trimmed.length() - 1) {
            return new ValidationResult(false, "", "", false, "Must contain exactly one '@'");
        }
        String local = trimmed.substring(0, at);
        String domain = trimmed.substring(at + 1).toLowerCase(Locale.ROOT);
        if (local.length() > 64) {
            return new ValidationResult(false, local, domain, false, "Local part exceeds 64 chars");
        }
        if (local.startsWith(".") || local.endsWith(".") || local.contains("..") || !LOCAL_PATTERN.matcher(local).matches()) {
            return new ValidationResult(false, local, domain, false, "Invalid local part syntax");
        }
        if (domain.length() > 253 || !domain.contains(".")) {
            return new ValidationResult(false, local, domain, false, "Invalid domain");
        }
        String[] labels = domain.split("\\.", -1);
        for (String label : labels) {
            if (!LABEL_PATTERN.matcher(label).matches()) {
                return new ValidationResult(false, local, domain, false, "Invalid domain label: " + label);
            }
        }
        if (labels[labels.length - 1].length() < 2) {
            return new ValidationResult(false, local, domain, false, "TLD must be at least 2 characters");
        }
        boolean disposable = disposableDomains != null && disposableDomains.contains(domain);
        return new ValidationResult(true, local, domain, disposable, "OK");
    }

    public static List<MxRecord> sortMxByPreference(List<MxRecord> records) {
        Objects.requireNonNull(records, "records");
        return records.stream()
                .sorted(Comparator.comparingInt(MxRecord::preference).thenComparing(MxRecord::exchange))
                .toList();
    }
}
