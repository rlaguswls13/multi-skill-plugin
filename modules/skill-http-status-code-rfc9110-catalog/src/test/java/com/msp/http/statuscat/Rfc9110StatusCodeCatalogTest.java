package com.msp.http.statuscat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Rfc9110StatusCodeCatalogTest {

    @Test
    void looksUpStandardRfc9110Metadata() {
        var ok = Rfc9110StatusCodeCatalog.lookup(200).orElseThrow();
        assertEquals("OK", ok.reasonPhrase());
        assertTrue(ok.heuristicallyCacheable());
        assertFalse(ok.retryable());

        var tooMany = Rfc9110StatusCodeCatalog.lookup(429).orElseThrow();
        assertTrue(tooMany.retryable());
        assertEquals(Rfc9110StatusCodeCatalog.StatusClass.CLIENT_ERROR, tooMany.statusClass());
    }

    @Test
    void classifiesArbitraryCodesCorrectly() {
        assertEquals(Rfc9110StatusCodeCatalog.StatusClass.SERVER_ERROR, Rfc9110StatusCodeCatalog.classify(599));
        assertEquals(Rfc9110StatusCodeCatalog.StatusClass.UNKNOWN, Rfc9110StatusCodeCatalog.classify(999));
    }

    @Test
    void returnsEmptyForUnknownCode() {
        assertTrue(Rfc9110StatusCodeCatalog.lookup(418).isEmpty());
    }
}
