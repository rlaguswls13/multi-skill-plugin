package com.msp.obs.excfingerprint;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Sentry-style exception grouping fingerprinter.
 * <p>
 * Unwraps the root cause (cycle-safe), filters framework/JDK stack frames, normalizes dynamic
 * tokens (UUIDs, timestamps, IPv4s, hex literals, emails, numbers) in exception messages,
 * and produces a deterministic SHA-256 hex fingerprint.
 */
public final class ExceptionFingerprinter {

    private static final HexFormat HEX = HexFormat.of();

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b");
    private static final Pattern ISO_TIMESTAMP_PATTERN = Pattern.compile(
            "\\b\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?(?:Z|[+-]\\d{2}:?\\d{2})?\\b");
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");
    private static final Pattern HEX_PATTERN = Pattern.compile(
            "\\b0[xX][0-9a-fA-F]+\\b");
    private static final Pattern NUMBER_PATTERN = Pattern.compile(
            "\\b\\d+(?:\\.\\d+)?\\b");
    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");

    private ExceptionFingerprinter() {
    }

    public static ExceptionFingerprint fingerprint(Throwable throwable) {
        return fingerprint(throwable, FingerprintConfig.defaults());
    }

    public static ExceptionFingerprint fingerprint(Throwable throwable, FingerprintConfig config) {
        Objects.requireNonNull(throwable, "throwable must not be null");
        Objects.requireNonNull(config, "config must not be null");

        Throwable target = config.unwrapRootCause() ? unwrapRootCause(throwable) : throwable;
        String rootCauseClass = target.getClass().getName();
        String normalizedMessage = normalizeMessage(target.getMessage());
        List<String> frames = extractSignificantFrames(target.getStackTrace(), config);

        StringBuilder canonical = new StringBuilder();
        canonical.append("class=").append(rootCauseClass).append('\n');
        if (config.includeNormalizedMessage()) {
            canonical.append("msg=").append(normalizedMessage).append('\n');
        }
        canonical.append("frames=");
        for (int i = 0; i < frames.size(); i++) {
            if (i > 0) {
                canonical.append('|');
            }
            canonical.append(frames.get(i));
        }

        String signature = canonical.toString();
        String hash = sha256Hex(signature);
        return new ExceptionFingerprint(hash, rootCauseClass, normalizedMessage, frames, signature);
    }

    /**
     * Normalizes dynamic tokens (UUID, ISO timestamp, email, IPv4, hex, numbers) in an error message.
     */
    public static String normalizeMessage(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String result = UUID_PATTERN.matcher(message).replaceAll("<UUID>");
        result = ISO_TIMESTAMP_PATTERN.matcher(result).replaceAll("<TIMESTAMP>");
        result = EMAIL_PATTERN.matcher(result).replaceAll("<EMAIL>");
        result = IPV4_PATTERN.matcher(result).replaceAll("<IP>");
        result = HEX_PATTERN.matcher(result).replaceAll("<HEX>");
        result = NUMBER_PATTERN.matcher(result).replaceAll("<NUM>");
        result = MULTI_WHITESPACE.matcher(result).replaceAll(" ").trim();
        return result;
    }

    private static Throwable unwrapRootCause(Throwable throwable) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = throwable;
        while (current.getCause() != null && visited.add(current)) {
            current = current.getCause();
        }
        return current;
    }

    private static List<String> extractSignificantFrames(StackTraceElement[] stackTrace, FingerprintConfig config) {
        if (stackTrace == null || stackTrace.length == 0) {
            return List.of();
        }
        List<String> appFrames = new ArrayList<>();
        for (StackTraceElement frame : stackTrace) {
            if (!isIgnored(frame.getClassName(), config.ignoredPackagePrefixes())) {
                appFrames.add(frame.getClassName() + "#" + frame.getMethodName());
                if (appFrames.size() >= config.maxFrames()) {
                    break;
                }
            }
        }
        if (!appFrames.isEmpty()) {
            return List.copyOf(appFrames);
        }
        // Fallback: if every frame belongs to ignored/framework packages, retain top N raw frames
        List<String> fallback = new ArrayList<>();
        int limit = Math.min(config.maxFrames(), stackTrace.length);
        for (int i = 0; i < limit; i++) {
            StackTraceElement frame = stackTrace[i];
            fallback.add(frame.getClassName() + "#" + frame.getMethodName());
        }
        return List.copyOf(fallback);
    }

    private static boolean isIgnored(String className, List<String> ignoredPrefixes) {
        for (String prefix : ignoredPrefixes) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
