package com.msp.crypto.jwsjson;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java RFC 7515 JWS Flattened and General JSON Serialization codec with HS256 signing/verification.
 */
public final class JwsJsonSerializationCodec {

    public record SignatureEntry(String protectedHeaderB64, String signatureB64) {}

    public record JwsDocument(String payloadB64, List<SignatureEntry> signatures) {
        public String payloadUtf8() {
            return new String(Base64.getUrlDecoder().decode(payloadB64), StandardCharsets.UTF_8);
        }
    }

    private static final Base64.Encoder B64U = Base64.getUrlEncoder().withoutPadding();
    private static final Pattern FIELD_PATTERN = Pattern.compile("\"([a-zA-Z0-9_]+)\"\\s*:\\s*\"([^\"]*)\"");

    private JwsJsonSerializationCodec() {
    }

    public static String signFlattenedHs256(String payloadUtf8, byte[] secretKey, String kid) {
        Objects.requireNonNull(payloadUtf8, "payloadUtf8 must not be null");
        Objects.requireNonNull(secretKey, "secretKey must not be null");
        String headerJson = kid == null
                ? "{\"alg\":\"HS256\"}"
                : "{\"alg\":\"HS256\",\"kid\":\"" + escapeJson(kid) + "\"}";
        String protB64 = B64U.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8));
        String payB64 = B64U.encodeToString(payloadUtf8.getBytes(StandardCharsets.UTF_8));
        String sigB64 = hmacSha256B64(protB64 + "." + payB64, secretKey);
        return "{\"payload\":\"" + payB64 + "\",\"protected\":\"" + protB64 + "\",\"signature\":\"" + sigB64 + "\"}";
    }

    public static String toGeneralJson(String payloadB64, List<SignatureEntry> signatures) {
        Objects.requireNonNull(payloadB64, "payloadB64 must not be null");
        Objects.requireNonNull(signatures, "signatures must not be null");
        if (signatures.isEmpty()) {
            throw new IllegalArgumentException("At least one signature is required");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("{\"payload\":\"").append(payloadB64).append("\",\"signatures\":[");
        for (int i = 0; i < signatures.size(); i++) {
            if (i > 0) sb.append(',');
            SignatureEntry e = signatures.get(i);
            sb.append("{\"protected\":\"").append(e.protectedHeaderB64())
                    .append("\",\"signature\":\"").append(e.signatureB64()).append("\"}");
        }
        sb.append("]}");
        return sb.toString();
    }

    public static JwsDocument parse(String jwsJson) {
        Objects.requireNonNull(jwsJson, "jwsJson must not be null");
        String payload = null;
        String flattenedProt = null;
        String flattenedSig = null;
        List<SignatureEntry> sigs = new ArrayList<>();

        int sigArrayIdx = jwsJson.indexOf("\"signatures\"");
        if (sigArrayIdx >= 0) {
            Matcher m = FIELD_PATTERN.matcher(jwsJson.substring(0, sigArrayIdx));
            while (m.find()) {
                if ("payload".equals(m.group(1))) payload = m.group(2);
            }
            String arrPart = jwsJson.substring(sigArrayIdx);
            Pattern entryPat = Pattern.compile("\\{[^{}]*\\}");
            Matcher em = entryPat.matcher(arrPart);
            while (em.find()) {
                String p = null;
                String s = null;
                Matcher fm = FIELD_PATTERN.matcher(em.group());
                while (fm.find()) {
                    if ("protected".equals(fm.group(1))) p = fm.group(2);
                    else if ("signature".equals(fm.group(1))) s = fm.group(2);
                }
                if (p != null && s != null) {
                    sigs.add(new SignatureEntry(p, s));
                }
            }
        } else {
            Matcher m = FIELD_PATTERN.matcher(jwsJson);
            while (m.find()) {
                switch (m.group(1)) {
                    case "payload" -> payload = m.group(2);
                    case "protected" -> flattenedProt = m.group(2);
                    case "signature" -> flattenedSig = m.group(2);
                    default -> {}
                }
            }
            if (flattenedProt != null && flattenedSig != null) {
                sigs.add(new SignatureEntry(flattenedProt, flattenedSig));
            }
        }
        if (payload == null || sigs.isEmpty()) {
            throw new IllegalArgumentException("Invalid JWS JSON serialization");
        }
        return new JwsDocument(payload, List.copyOf(sigs));
    }

    public static boolean verifyAnyHs256(JwsDocument doc, byte[] secretKey) {
        Objects.requireNonNull(doc, "doc must not be null");
        Objects.requireNonNull(secretKey, "secretKey must not be null");
        for (SignatureEntry entry : doc.signatures()) {
            String expected = hmacSha256B64(entry.protectedHeaderB64() + "." + doc.payloadB64(), secretKey);
            if (MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.US_ASCII),
                    entry.signatureB64().getBytes(StandardCharsets.US_ASCII))) {
                return true;
            }
        }
        return false;
    }

    private static String hmacSha256B64(String signingInput, byte[] key) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return B64U.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
