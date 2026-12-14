package com.msp.cloud.s3sigv4;

import com.msp.cloud.s3sigv4.S3PresignedV4Signer.PresignRequest;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class S3PresignedV4SignerTest {

    @Test
    void generatesDeterministicSigV4PresignedUrl() {
        var req = new PresignRequest("GET", "my-bucket", "docs/hello world.txt", "ap-northeast-2",
                "AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY",
                Instant.parse("2026-06-15T12:00:00Z"), 3600);
        String url1 = S3PresignedV4Signer.presignUrl(req);
        String url2 = S3PresignedV4Signer.presignUrl(req);

        assertEquals(url1, url2);
        assertTrue(url1.startsWith("https://my-bucket.s3.ap-northeast-2.amazonaws.com/docs/hello%20world.txt?"));
        assertTrue(url1.contains("X-Amz-Algorithm=AWS4-HMAC-SHA256"));
        assertTrue(url1.contains("X-Amz-Expires=3600"));
        assertTrue(url1.contains("X-Amz-Signature="));
        String sig = url1.substring(url1.indexOf("X-Amz-Signature=") + "X-Amz-Signature=".length());
        assertEquals(64, sig.length());
    }

    @Test
    void producesDifferentSignaturesForDifferentSecretsOrMethods() {
        Instant ts = Instant.parse("2026-06-15T12:00:00Z");
        String getUrl = S3PresignedV4Signer.presignUrl(new PresignRequest("GET", "b", "k", "us-east-1", "AK", "SK1", ts, 60));
        String putUrl = S3PresignedV4Signer.presignUrl(new PresignRequest("PUT", "b", "k", "us-east-1", "AK", "SK1", ts, 60));
        assertNotEquals(getUrl, putUrl);
    }

    @Test
    void rejectsInvalidExpirationRange() {
        Instant ts = Instant.parse("2026-06-15T12:00:00Z");
        assertThrows(IllegalArgumentException.class, () ->
                new PresignRequest("GET", "b", "k", "us-east-1", "AK", "SK", ts, 0));
        assertThrows(IllegalArgumentException.class, () ->
                new PresignRequest("GET", "b", "k", "us-east-1", "AK", "SK", ts, 700_000));
    }
}
