package com.msp.obs.excfingerprint;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExceptionFingerprinterTest {

    @Test
    void shouldProduceIdenticalFingerprintForDynamicIdsAndTokens() {
        IllegalStateException e1 = new IllegalStateException(
                "Order 550e8400-e29b-41d4-a716-446655440000 for user alice@example.com from 10.0.1.5 failed at 2026-05-01T10:15:30Z with code 0x1A4F (retry 3)");
        IllegalStateException e2 = new IllegalStateException(
                "Order 123e4567-e89b-12d3-a456-426614174000 for user bob@corp.io from 192.168.0.99 failed at 2026-12-09T22:00:01Z with code 0xBEEF (retry 99)");

        StackTraceElement[] trace = {
                new StackTraceElement("com.myapp.order.OrderService", "placeOrder", "OrderService.java", 42),
                new StackTraceElement("com.myapp.web.OrderController", "create", "OrderController.java", 18)
        };
        e1.setStackTrace(trace);
        e2.setStackTrace(trace);

        ExceptionFingerprint fp1 = ExceptionFingerprinter.fingerprint(e1);
        ExceptionFingerprint fp2 = ExceptionFingerprinter.fingerprint(e2);

        assertEquals(fp1.fingerprintHex(), fp2.fingerprintHex());
        assertEquals(64, fp1.fingerprintHex().length());
        assertEquals(
                "Order <UUID> for user <EMAIL> from <IP> failed at <TIMESTAMP> with code <HEX> (retry <NUM>)",
                fp1.normalizedMessage()
        );
    }

    @Test
    void shouldFilterFrameworkFramesAndRetainApplicationFrames() {
        RuntimeException ex = new RuntimeException("DB timeout after 3000 ms");
        ex.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("org.hibernate.engine.jdbc.Spi", "execute", "Spi.java", 100),
                new StackTraceElement("org.springframework.aop.Proxy", "invoke", "Proxy.java", 55),
                new StackTraceElement("java.lang.reflect.Method", "invoke", "Method.java", 580),
                new StackTraceElement("com.acme.repo.UserRepo", "findById", "UserRepo.java", 29),
                new StackTraceElement("com.acme.service.UserService", "loadUser", "UserService.java", 77)
        });

        ExceptionFingerprint fp = ExceptionFingerprinter.fingerprint(ex);
        assertEquals(
                List.of("com.acme.repo.UserRepo#findById", "com.acme.service.UserService#loadUser"),
                fp.significantFrames()
        );
    }

    @Test
    void shouldUnwrapRootCauseConsistentlyAcrossDifferentWrappers() {
        IOException root1 = new IOException("Connection reset by peer 10.0.0.1");
        IOException root2 = new IOException("Connection reset by peer 10.0.0.2");
        StackTraceElement[] rootTrace = {
                new StackTraceElement("com.acme.net.HttpClient", "send", "HttpClient.java", 112)
        };
        root1.setStackTrace(rootTrace);
        root2.setStackTrace(rootTrace);

        RuntimeException wrapped1 = new RuntimeException("Outer wrapper A", root1);
        IllegalStateException wrapped2 = new IllegalStateException("Outer wrapper B", root2);

        ExceptionFingerprint fp1 = ExceptionFingerprinter.fingerprint(wrapped1);
        ExceptionFingerprint fp2 = ExceptionFingerprinter.fingerprint(wrapped2);

        assertEquals("java.io.IOException", fp1.rootCauseClass());
        assertEquals(fp1.fingerprintHex(), fp2.fingerprintHex());
    }

    @Test
    void shouldProduceDistinctFingerprintsForDifferentRootCausesOrCallSites() {
        RuntimeException e1 = new IllegalArgumentException("Invalid state");
        RuntimeException e2 = new IllegalStateException("Invalid state");
        StackTraceElement[] trace = {
                new StackTraceElement("com.acme.App", "run", "App.java", 10)
        };
        e1.setStackTrace(trace);
        e2.setStackTrace(trace);

        assertNotEquals(
                ExceptionFingerprinter.fingerprint(e1).fingerprintHex(),
                ExceptionFingerprinter.fingerprint(e2).fingerprintHex()
        );
    }

    @Test
    void shouldRespectMaxFramesAndFallbackWhenAllFramesAreFramework() {
        RuntimeException ex = new RuntimeException("Only framework frames");
        ex.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("java.util.ArrayList", "get", "ArrayList.java", 427),
                new StackTraceElement("org.springframework.web.Servlet", "service", "Servlet.java", 10),
                new StackTraceElement("org.apache.catalina.Valve", "invoke", "Valve.java", 20)
        });

        FingerprintConfig config = new FingerprintConfig(2, FingerprintConfig.DEFAULT_IGNORED_PREFIXES, false, true);
        ExceptionFingerprint fp = ExceptionFingerprinter.fingerprint(ex, config);

        assertEquals(2, fp.significantFrames().size());
        assertEquals("java.util.ArrayList#get", fp.significantFrames().get(0));
        assertFalse(fp.canonicalSignature().contains("msg="));
    }

    @Test
    void shouldRejectNullInputsAndInvalidConfig() {
        assertThrows(NullPointerException.class, () -> ExceptionFingerprinter.fingerprint(null));
        assertThrows(IllegalArgumentException.class, () -> new FingerprintConfig(0, List.of(), true, true));
        assertEquals("", ExceptionFingerprinter.normalizeMessage(null));
        assertEquals("", ExceptionFingerprinter.normalizeMessage("   "));
    }
}
