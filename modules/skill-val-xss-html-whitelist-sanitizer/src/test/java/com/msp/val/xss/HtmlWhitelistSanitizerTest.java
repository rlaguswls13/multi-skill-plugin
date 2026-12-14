package com.msp.val.xss;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HtmlWhitelistSanitizerTest {

    @Test
    void stripsScriptsEventHandlersAndJavascriptUrls() {
        var sanitizer = HtmlWhitelistSanitizer.basicFormatting();
        String dirty = "<p onclick=\"alert(1)\">Hello <b>world</b><script>evil()</script><a href=\"javascript:alert(1)\">bad</a></p>";
        String clean = sanitizer.sanitize(dirty);
        assertEquals("<p>Hello <b>world</b><a>bad</a></p>", clean);
    }

    @Test
    void preservesSafeHttpsLinksAndTitles() {
        var sanitizer = HtmlWhitelistSanitizer.basicFormatting();
        String clean = sanitizer.sanitize("<a href=\"https://example.com\" title=\"Docs\" style=\"color:red\">Link</a>");
        assertEquals("<a href=\"https://example.com\" title=\"Docs\">Link</a>", clean);
    }

    @Test
    void stripsDisallowedTagsKeepingInnerText() {
        var sanitizer = HtmlWhitelistSanitizer.basicFormatting();
        assertEquals("Safe text", sanitizer.sanitize("<div><span>Safe text</span></div>"));
    }
}
