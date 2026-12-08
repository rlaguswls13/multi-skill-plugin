package com.msp.multipart;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MultipartStreamParserTest {

    @Test
    @DisplayName("Parse standard form-data with text field and file")
    void testParseMultipart() throws Exception {
        String boundary = "----WebKitFormBoundary7MA4YWxkTrZu0gW";
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"username\"\r\n\r\n"
                + "tester123\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"upload\"; filename=\"memo.txt\"\r\n"
                + "Content-Type: text/plain\r\n\r\n"
                + "Hello MultiPart World!\r\n"
                + "--" + boundary + "--\r\n";

        InputStream in = new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
        try (MultipartResult result = MultipartStreamParser.parse(in, boundary, 1024)) {
            assertEquals(2, result.parts().size());

            // Field 1
            MultipartPart userPart = result.getPart("username").orElseThrow();
            assertEquals("username", userPart.name());
            assertNull(userPart.filename());
            assertFalse(userPart.isFile());
            assertEquals("tester123", userPart.asString());
            assertTrue(userPart.isInMemory());

            // Field 2 (File)
            MultipartPart filePart = result.getPart("upload").orElseThrow();
            assertEquals("upload", filePart.name());
            assertEquals("memo.txt", filePart.filename());
            assertTrue(filePart.isFile());
            assertEquals("text/plain", filePart.contentType());
            assertEquals("Hello MultiPart World!", filePart.asString());
        }
    }

    @Test
    @DisplayName("Disk swap on memory threshold exceeded")
    void testDiskSwapThreshold() throws Exception {
        String boundary = "===Boundary===";
        String bigPayload = "A".repeat(200);
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"bigfile\"; filename=\"big.dat\"\r\n\r\n"
                + bigPayload + "\r\n"
                + "--" + boundary + "--\r\n";

        InputStream in = new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
        Path tempPath = null;
        try (MultipartResult result = MultipartStreamParser.parse(in, boundary, 50)) { // 50 bytes threshold
            MultipartPart part = result.getPart("bigfile").orElseThrow();
            assertFalse(part.isInMemory());
            assertNotNull(part.tempFilePath());
            assertTrue(Files.exists(part.tempFilePath()));
            tempPath = part.tempFilePath();
            assertEquals(bigPayload, part.asString());
        }

        // Temp file should be deleted on close
        assertNotNull(tempPath);
        assertFalse(Files.exists(tempPath));
    }

    @Test
    @DisplayName("Reject null InputStream or null boundary")
    void testNullArgumentsRejected() {
        InputStream empty = new ByteArrayInputStream(new byte[0]);
        assertThrows(NullPointerException.class, () -> MultipartStreamParser.parse(null, "b"));
        assertThrows(NullPointerException.class, () -> MultipartStreamParser.parse(empty, null));
        assertThrows(NullPointerException.class, () -> MultipartStreamParser.parse(null, "b", 128));
        assertThrows(NullPointerException.class, () -> MultipartStreamParser.parse(empty, null, 128));
    }

    @Test
    @DisplayName("Support LF-only line endings, case-insensitive headers, and field lookup helpers")
    void testLfLineEndingsAndFieldHelpers() throws Exception {
        String boundary = "lf-boundary";
        String body = "--" + boundary + "\n"
                + "CONTENT-DISPOSITION: form-data; name=\"greeting\"\n"
                + "X-Custom-Header: custom-val\n\n"
                + "안녕하세요\n"
                + "--" + boundary + "--\n";

        try (MultipartResult result = MultipartStreamParser.parse(
                new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)), boundary)) {
            assertEquals(1, result.parts().size());
            assertEquals("안녕하세요", result.getFieldValue("greeting").orElseThrow());
            assertTrue(result.getPart("missing").isEmpty());
            assertTrue(result.getFieldValue("missing").isEmpty());

            MultipartPart part = result.getPart("greeting").orElseThrow();
            assertEquals("text/plain", part.contentType());
            assertEquals("custom-val", part.headers().get("x-custom-header"));
            assertEquals("안녕하세요".getBytes(StandardCharsets.UTF_8).length, part.size());
        }
    }

    @Test
    @DisplayName("Verify exact memory threshold boundary and openStream for memory and disk parts")
    void testExactThresholdBoundaryAndOpenStream() throws Exception {
        String boundary = "edge-boundary";
        String exactPayload = "1234567890"; // 10 bytes
        String overPayload = "12345678901"; // 11 bytes
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"exact\"\r\n\r\n"
                + exactPayload + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"over\"\r\n\r\n"
                + overPayload + "\r\n"
                + "--" + boundary + "--\r\n";

        try (MultipartResult result = MultipartStreamParser.parse(
                new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)), boundary, 10)) {
            MultipartPart exactPart = result.getPart("exact").orElseThrow();
            assertTrue(exactPart.isInMemory());
            assertNull(exactPart.tempFilePath());
            try (InputStream s = exactPart.openStream()) {
                assertEquals(exactPayload, new String(s.readAllBytes(), StandardCharsets.UTF_8));
            }

            MultipartPart overPart = result.getPart("over").orElseThrow();
            assertFalse(overPart.isInMemory());
            assertNotNull(overPart.tempFilePath());
            try (InputStream s = overPart.openStream()) {
                assertEquals(overPayload, new String(s.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
    }

    @Test
    @DisplayName("Preserve raw binary payload and handle missing boundary gracefully")
    void testBinaryPayloadAndMissingBoundary() throws Exception {
        String boundary = "bin-boundary";
        byte[] binaryData = new byte[]{0x00, 0x01, 0x7F, (byte) 0x80, (byte) 0xFE, (byte) 0xFF};

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        baos.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"bin\"; filename=\"raw.bin\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        baos.write(binaryData);
        baos.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));

        try (MultipartResult result = MultipartStreamParser.parse(new ByteArrayInputStream(baos.toByteArray()), boundary)) {
            MultipartPart binPart = result.getPart("bin").orElseThrow();
            assertEquals("application/octet-stream", binPart.contentType());
            assertArrayEquals(binaryData, binPart.bytes());
            assertThrows(UnsupportedOperationException.class, () -> result.parts().clear());
        }

        try (MultipartResult emptyResult = MultipartStreamParser.parse(
                new ByteArrayInputStream("no boundary here".getBytes(StandardCharsets.UTF_8)), boundary)) {
            assertTrue(emptyResult.parts().isEmpty());
        }
    }
}
