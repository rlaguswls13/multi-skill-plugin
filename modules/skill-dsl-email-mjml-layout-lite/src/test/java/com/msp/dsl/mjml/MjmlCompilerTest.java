package com.msp.dsl.mjml;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MjmlCompilerTest {

    @Test
    void compilesCompleteResponsiveEmailWithAllSupportedComponents() {
        String mjml = """
                <mjml>
                  <mj-head>
                    <mj-title>Welcome Email</mj-title>
                    <mj-preview>Start building with Java 21</mj-preview>
                  </mj-head>
                  <mj-body background-color="#f4f4f5">
                    <mj-section background-color="#ffffff" padding="24px 0">
                      <mj-column>
                        <mj-image src="https://example.com/logo.png" alt="Logo" width="120px" />
                        <mj-text font-size="18px" color="#111827">Welcome aboard!</mj-text>
                        <mj-divider border-color="#d1d5db" />
                        <mj-button href="https://example.com/start" background-color="#2563eb">Get Started</mj-button>
                      </mj-column>
                    </mj-section>
                  </mj-body>
                </mjml>
                """;

        MjmlCompileResult result = new MjmlCompiler().compile(mjml);
        assertTrue(result.warnings().isEmpty());
        String html = result.html();
        assertTrue(html.startsWith("<!doctype html>"));
        assertTrue(html.contains("<title>Welcome Email</title>"));
        assertTrue(html.contains("Start building with Java 21"));
        assertTrue(html.contains("max-width:600px"));
        assertTrue(html.contains("@media only screen and (max-width:480px)"));
        assertTrue(html.contains("src=\"https://example.com/logo.png\""));
        assertTrue(html.contains("href=\"https://example.com/start\""));
        assertTrue(html.contains("border-top:1px solid #d1d5db"));
    }

    @Test
    void calculatesAutoWidthsForMultiColumnSections() {
        String mjml = """
                <mjml>
                  <mj-body>
                    <mj-section>
                      <mj-column><mj-text>Left</mj-text></mj-column>
                      <mj-column><mj-text>Right</mj-text></mj-column>
                    </mj-section>
                  </mj-body>
                </mjml>
                """;
        String html = MjmlCompiler.compileDefault(mjml);
        assertTrue(html.contains("width:50%"));
        assertTrue(html.contains(">Left<"));
        assertTrue(html.contains(">Right<"));
    }

    @Test
    void escapesHtmlTextAndAttributesToPreventXss() {
        String mjml = """
                <mjml>
                  <mj-body>
                    <mj-section>
                      <mj-column>
                        <mj-text>&lt;script&gt;alert("xss")&lt;/script&gt;</mj-text>
                        <mj-image src="https://example.com/a.png" alt="A &amp; B" />
                      </mj-column>
                    </mj-section>
                  </mj-body>
                </mjml>
                """;
        String html = MjmlCompiler.compileDefault(mjml);
        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;"));
        assertTrue(html.contains("alt=\"A &amp; B\""));
    }

    @Test
    void blocksJavascriptUrlsAndUnsafeCssInjection() {
        String badHref = "<mjml><mj-body><mj-section><mj-column><mj-button href=\"javascript:alert(1)\">Click</mj-button></mj-column></mj-section></mj-body></mjml>";
        assertThrows(MjmlException.class, () -> MjmlCompiler.compileDefault(badHref));

        String badCss = "<mjml><mj-body background-color=\"red;background:url(javascript:alert(1))\"><mj-section/></mj-body></mjml>";
        assertThrows(MjmlException.class, () -> MjmlCompiler.compileDefault(badCss));
    }

    @Test
    void recordsWarningsForUnsupportedTagsAndRejectsMalformedXml() {
        String withUnknown = "<mjml><mj-body><mj-section><mj-column><mj-spacer/></mj-column></mj-section></mj-body></mjml>";
        MjmlCompileResult result = new MjmlCompiler().compile(withUnknown);
        assertEquals(1, result.warnings().size());
        assertTrue(result.warnings().get(0).contains("mj-spacer"));

        assertThrows(MjmlException.class, () -> MjmlCompiler.compileDefault("<mjml><mj-body></mjml>"));
        assertThrows(MjmlException.class, () -> MjmlCompiler.compileDefault("<html/>"));
        assertThrows(MjmlException.class, () -> MjmlCompiler.compileDefault("<mjml/>"));
    }
}
