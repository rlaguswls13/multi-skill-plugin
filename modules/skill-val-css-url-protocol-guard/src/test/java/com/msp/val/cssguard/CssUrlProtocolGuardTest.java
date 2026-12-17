package com.msp.val.cssguard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CssUrlProtocolGuardTest {

    @Test
    void allowsHttpsAndRelativeUrls() {
        var res = CssUrlProtocolGuard.inspect("background: url('https://cdn.example.com/bg.png'); color: #333;");
        assertTrue(res.safe());
        assertTrue(CssUrlProtocolGuard.isSafeUrl("/assets/logo.svg"));
    }

    @Test
    void blocksJavascriptDataAndExpressionPayloads() {
        var res = CssUrlProtocolGuard.inspect("background: url(javascript:alert(1)); width: expression(1+1);");
        assertFalse(res.safe());
        assertEquals(2, res.violations().size());
    }

    @Test
    void blocksAtImportAndObfuscatedComments() {
        var res = CssUrlProtocolGuard.inspect("@import url('https://evil.test/x.css'); /*c*/ background: url(data:text/html,x);");
        assertFalse(res.safe());
        assertTrue(res.violations().size() >= 2);
    }
}
