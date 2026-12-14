package com.msp.test.mockdns;

import org.junit.jupiter.api.Test;

import java.net.UnknownHostException;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MockDnsResolverTest {

    @Test
    void resolvesAAndAAAARecordsCaseInsensitively() throws Exception {
        MockDnsResolver dns = new MockDnsResolver()
                .addA("API.Example.COM.", "10.0.0.1", "10.0.0.2")
                .addAAAA("api.example.com", "2001:db8::1");

        assertEquals(List.of("10.0.0.1", "10.0.0.2"), dns.resolveA("api.example.com"));
        assertEquals(List.of("2001:db8::1"), dns.resolve("API.EXAMPLE.COM", MockDnsResolver.RecordType.AAAA));
        assertEquals(2, dns.queryCount("api.example.com"));
    }

    @Test
    void resolvesWildcardAndCnameChaining() throws Exception {
        MockDnsResolver dns = new MockDnsResolver()
                .addA("*.svc.internal", "192.168.10.50")
                .addCname("payments.app.local", "pay.svc.internal");

        assertEquals(List.of("192.168.10.50"), dns.resolveA("auth.svc.internal"));
        assertEquals(List.of("192.168.10.50"), dns.resolveA("payments.app.local"));
    }

    @Test
    void resolvesTxtAndMxRecords() throws Exception {
        MockDnsResolver dns = new MockDnsResolver()
                .addTxt("example.com", "v=spf1 include:_spf.example.com ~all")
                .addMx("example.com", "10 mail1.example.com");

        assertEquals(List.of("v=spf1 include:_spf.example.com ~all"),
                dns.resolve("example.com", MockDnsResolver.RecordType.TXT));
        assertEquals(List.of("10 mail1.example.com"),
                dns.resolve("example.com", MockDnsResolver.RecordType.MX));
    }

    @Test
    void injectsFaultAndRecoversAfterClear() throws Exception {
        MockDnsResolver dns = new MockDnsResolver()
                .addA("db.internal", "10.1.1.10")
                .injectFailure("db.internal", "SERVFAIL");

        UnknownHostException ex = assertThrows(UnknownHostException.class, () -> dns.resolveA("db.internal"));
        assertTrue(ex.getMessage().contains("SERVFAIL"));

        dns.clearFailure("db.internal");
        assertEquals(List.of("10.1.1.10"), dns.resolveA("db.internal"));
    }

    @Test
    void injectsLatencyAndThrowsForUnknownHost() throws Exception {
        MockDnsResolver dns = new MockDnsResolver()
                .addA("slow.internal", "10.2.2.2")
                .injectLatency("slow.internal", Duration.ofMillis(35));

        long start = System.nanoTime();
        assertEquals(List.of("10.2.2.2"), dns.resolveA("slow.internal"));
        long elapsedMs = Duration.ofNanos(System.nanoTime() - start).toMillis();
        assertTrue(elapsedMs >= 25, "Expected >= 25ms, got " + elapsedMs);

        assertThrows(UnknownHostException.class, () -> dns.resolveA("missing.internal"));
    }
}
