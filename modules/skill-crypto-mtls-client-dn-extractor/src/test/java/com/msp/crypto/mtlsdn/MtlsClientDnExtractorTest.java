package com.msp.crypto.mtlsdn;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MtlsClientDnExtractorTest {

    @Test
    void extractsCnMultipleOusOrganizationAndCountry() {
        var id = MtlsClientDnExtractor.parseDn("CN=payments-svc.prod,OU=Payments,OU=Platform,O=Acme Corp,C=KR");
        assertEquals(Optional.of("payments-svc.prod"), id.commonName());
        assertEquals(List.of("Payments", "Platform"), id.organizationalUnits());
        assertEquals(Optional.of("Acme Corp"), id.organization());
        assertEquals(Optional.of("KR"), id.country());
    }

    @Test
    void handlesEscapedCommasInRdnValues() {
        var id = MtlsClientDnExtractor.parseDn("CN=api.client,O=Acme\\, Inc.,C=US");
        assertEquals(Optional.of("api.client"), id.commonName());
        assertEquals(Optional.of("Acme, Inc."), id.organization());
    }

    @Test
    void rejectsMalformedDn() {
        assertThrows(IllegalArgumentException.class, () -> MtlsClientDnExtractor.parseDn("NOT_A_VALID_DN"));
    }
}
