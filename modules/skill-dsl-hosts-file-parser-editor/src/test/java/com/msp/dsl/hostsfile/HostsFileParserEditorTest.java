package com.msp.dsl.hostsfile;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HostsFileParserEditorTest {

    @Test
    void resolvesHostnamesIgnoringComments() {
        String raw = "# Local loopback\n127.0.0.1 localhost dev.local # inline\n10.0.0.5 api.internal";
        var editor = HostsFileParserEditor.parse(raw);
        assertEquals("127.0.0.1", editor.resolveIp("dev.local").orElseThrow());
        assertEquals("10.0.0.5", editor.resolveIp("api.internal").orElseThrow());
        assertTrue(editor.resolveIp("missing").isEmpty());
    }

    @Test
    void upsertsExistingAndNewEntriesPreservingComments() {
        var editor = HostsFileParserEditor.parse("# Managed\n10.0.0.1 db.local");
        editor.upsert("10.0.0.2", "db.local").upsert("10.0.0.9", "cache.local");
        String rendered = editor.render();
        assertTrue(rendered.startsWith("# Managed"));
        assertEquals("10.0.0.2", editor.resolveIp("db.local").orElseThrow());
        assertEquals("10.0.0.9", editor.resolveIp("cache.local").orElseThrow());
    }

    @Test
    void handlesEmptyHostsContent() {
        var editor = HostsFileParserEditor.parse("");
        editor.upsert("127.0.0.1", "localhost");
        assertEquals("127.0.0.1\tlocalhost", editor.render());
    }
}
