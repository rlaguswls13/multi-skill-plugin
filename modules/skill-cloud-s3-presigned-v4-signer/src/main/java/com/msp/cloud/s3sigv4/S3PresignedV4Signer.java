package com.msp.cloud.s3sigv4;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Pure Java 21 AWS Signature Version 4 (HMAC-SHA256) S3 Presigned URL generator (Zero 3rd-party SDK).
 */
public final class S3PresignedV4Signer {

    private static final DateTimeFormatter AMZ_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DATE_STAMP_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    public record PresignRequest(String method, String bucket, String objectKey, String region,
                                 String accessKeyId, String secretAccessKey,
                                 Instant signedAt, long expiresSeconds) {
        public PresignRequest {
            Objects.requireNonNull(method, "method");
            Objects.requireNonNull(bucket, "bucket");
            Objects.requireNonNull(objectKey, "objectKey");
            Objects.requireNonNull(region, "region");
            Objects.requireNonNull(accessKeyId, "accessKeyId");
            Objects.requireNonNull(secretAccessKey, "secretAccessKey");
            Objects.requireNonNull(signedAt, "signedAt");
            if (expiresSeconds < 1 || expiresSeconds > 604_800) {
                throw new IllegalArgumentException("expiresSeconds must be 1..604800");
            }
        }
    }

    private S3PresignedV4Signer() {
    }

    public static String presignUrl(PresignRequest req) {
        Objects.requireNonNull(req, "req");
        String host = req.bucket() + ".s3." + req.region() + ".amazonaws.com";
        String canonicalUri = "/" + encodePath(req.objectKey().startsWith("/") ? req.objectKey().substring(1) : req.objectKey());
        String amzDate = AMZ_DATE_FMT.format(req.signedAt());
        String dateStamp = DATE_STAMP_FMT.format(req.signedAt());
        String credentialScope = dateStamp + "/" + req.region() + "/s3/aws4_request";

        String canonicalQuery = "X-Amz-Algorithm=AWS4-HMAC-SHA256"
                + "&X-Amz-Credential=" + uriEncode(req.accessKeyId() + "/" + credentialScope)
                + "&X-Amz-Date=" + amzDate
                + "&X-Amz-Expires=" + req.expiresSeconds()
                + "&X-Amz-SignedHeaders=host";

        String canonicalHeaders = "host:" + host + "\n";
        String canonicalRequest = req.method().toUpperCase() + "\n"
                + canonicalUri + "\n"
                + canonicalQuery + "\n"
                + canonicalHeaders + "\n"
                + "host\n"
                + "UNSIGNED-PAYLOAD";

        String stringToSign = "AWS4-HMAC-SHA256\n"
                + amzDate + "\n"
                + credentialScope + "\n"
                + sha256Hex(canonicalRequest);

        byte[] kDate = hmacSha256(("AWS4" + req.secretAccessKey()).getBytes(StandardCharsets.UTF_8), dateStamp);
        byte[] kRegion = hmacSha256(kDate, req.region());
        byte[] kService = hmacSha256(kRegion, "s3");
        byte[] kSigning = hmacSha256(kService, "aws4_request");
        String signature = HexFormat.of().formatHex(hmacSha256(kSigning, stringToSign));

        return "https://" + host + canonicalUri + "?" + canonicalQuery + "&X-Amz-Signature=" + signature;
    }

    private static byte[] hmacSha256(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encodePath(String path) {
        StringBuilder sb = new StringBuilder();
        for (String seg : path.split("/", -1)) {
            if (!sb.isEmpty()) sb.append('/');
            sb.append(uriEncode(seg));
        }
        return sb.toString();
    }

    private static String uriEncode(String input) {
        StringBuilder sb = new StringBuilder();
        for (byte b : input.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (b & 0xFF);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '-' || c == '~' || c == '.') {
                sb.append(c);
            } else {
                sb.append(String.format("%%%02X", b & 0xFF));
            }
        }
        return sb.toString();
    }
}
