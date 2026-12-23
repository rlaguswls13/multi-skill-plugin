package com.msp.text.secretscan;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scans source code and log text for leaked API keys, JWTs, AWS keys, GitHub PATs, and PEM private keys.
 */
public final class SecretTokenLeakScanner {

    public enum SecretType {
        AWS_ACCESS_KEY,
        GITHUB_TOKEN,
        JWT_TOKEN,
        PEM_PRIVATE_KEY,
        GENERIC_API_KEY
    }

    public record Finding(SecretType type, int start, int end, String maskedPreview) {
    }

    private record Rule(SecretType type, Pattern pattern) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule(SecretType.PEM_PRIVATE_KEY, Pattern.compile("-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----")),
            new Rule(SecretType.AWS_ACCESS_KEY, Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b")),
            new Rule(SecretType.GITHUB_TOKEN, Pattern.compile("\\bgh[pousr]_[A-Za-z0-9]{20,}\\b")),
            new Rule(SecretType.JWT_TOKEN, Pattern.compile("\\beyJ[A-Za-z0-9_-]{8,}\\.eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b")),
            new Rule(SecretType.GENERIC_API_KEY, Pattern.compile("\\bsk_(?:live|test)_[A-Za-z0-9]{16,}\\b"))
    );

    private SecretTokenLeakScanner() {
    }

    public static List<Finding> scan(String text) {
        if (text == null || text.isEmpty()) return List.of();
        List<Finding> findings = new ArrayList<>();
        for (Rule rule : RULES) {
            Matcher m = rule.pattern().matcher(text);
            while (m.find()) {
                String match = m.group();
                String preview = match.length() <= 8 ? "****" : match.substring(0, 4) + "****" + match.substring(match.length() - 4);
                findings.add(new Finding(rule.type(), m.start(), m.end(), preview));
            }
        }
        return List.copyOf(findings);
    }

    public static String redactAll(String text) {
        if (text == null || text.isEmpty()) return "";
        String out = text;
        for (Rule rule : RULES) {
            out = rule.pattern().matcher(out).replaceAll("[REDACTED:" + rule.type().name() + "]");
        }
        return out;
    }
}
