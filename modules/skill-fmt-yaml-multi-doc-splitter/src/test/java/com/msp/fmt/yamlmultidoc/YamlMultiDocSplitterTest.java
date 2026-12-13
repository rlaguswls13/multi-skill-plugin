package com.msp.fmt.yamlmultidoc;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class YamlMultiDocSplitterTest {

    @Test
    void splitsMultiDocStreamIgnoringMarkersInsideBlockScalars() {
        String stream = """
                # Leading stream comment
                ---
                kind: ConfigMap
                note: |
                  line 1
                  ---
                  not a separator
                ...
                ---
                kind: Service
                port: 8080
                """;
        List<String> docs = YamlMultiDocSplitter.splitRaw(stream);
        assertEquals(2, docs.size());
        assertTrue(docs.get(0).contains("not a separator"));
        assertTrue(docs.get(1).contains("kind: Service"));
    }

    @Test
    void mergesDocumentsAndRoundTripsCleanly() {
        List<String> docs = List.of(
                "name: alpha\nreplicas: 2",
                "name: beta\nreplicas: 3"
        );
        String merged = YamlMultiDocSplitter.mergeRaw(docs);
        assertTrue(merged.startsWith("---\n"));

        List<String> splitBack = YamlMultiDocSplitter.splitRaw(merged);
        assertEquals(docs, splitBack);
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolvesScalarAnchorsAndAliases() {
        String yaml = """
                primary_host: &db_host "db.prod.internal"
                replica_host: *db_host
                port: &db_port 5432
                backup_port: *db_port
                """;
        Map<String, Object> doc = (Map<String, Object>) YamlMultiDocSplitter.parseDocument(yaml);
        assertEquals("db.prod.internal", doc.get("primary_host"));
        assertEquals("db.prod.internal", doc.get("replica_host"));
        assertEquals(5432L, doc.get("port"));
        assertEquals(5432L, doc.get("backup_port"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolvesMappingAnchorAndMergeKeyWithLocalOverridePrecedence() {
        String yaml = """
                defaults: &defaults
                  timeout: 30
                  retries: 3
                  tls: true
                billing:
                  <<: *defaults
                  retries: 5
                  service: billing-api
                """;
        Map<String, Object> doc = (Map<String, Object>) YamlMultiDocSplitter.parseDocument(yaml);
        Map<String, Object> billing = (Map<String, Object>) doc.get("billing");
        assertEquals(30L, billing.get("timeout"));
        assertEquals(5L, billing.get("retries")); // local override wins
        assertEquals(Boolean.TRUE, billing.get("tls"));
        assertEquals("billing-api", billing.get("service"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolvesMultiAliasMergeKeysAndSequenceAnchors() {
        String yaml = """
                base: &base
                  a: 1
                  b: 2
                extra: &extra
                  b: 20
                  c: 30
                ports: &std_ports [80, 443]
                merged:
                  <<: [*extra, *base]
                  allowed_ports: *std_ports
                """;
        Map<String, Object> doc = (Map<String, Object>) YamlMultiDocSplitter.parseDocument(yaml);
        Map<String, Object> merged = (Map<String, Object>) doc.get("merged");
        assertEquals(1L, merged.get("a"));
        assertEquals(20L, merged.get("b")); // *extra listed before *base takes precedence
        assertEquals(30L, merged.get("c"));
        assertEquals(List.of(80L, 443L), merged.get("allowed_ports"));
    }

    @Test
    void enforcesDocumentScopedAnchorIsolationAndRejectsUndefinedAlias() {
        String crossDocLeak = """
                ---
                shared: &secret "doc1-only"
                ---
                leaked: *secret
                """;
        assertThrows(YamlMultiDocException.class, () -> YamlMultiDocSplitter.parseAll(crossDocLeak));
        assertThrows(YamlMultiDocException.class, () -> YamlMultiDocSplitter.parseDocument("x: *nonexistent"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void splitsAndResolvesMultiDocumentManifestStream() {
        String manifests = """
                ---
                kind: Deployment
                spec:
                  replicas: 3
                ---
                kind: Service
                spec:
                  ports:
                    - 80
                    - 443
                """;
        List<YamlDocument> docs = YamlMultiDocSplitter.splitAndResolve(manifests);
        assertEquals(2, docs.size());
        assertEquals(0, docs.get(0).index());
        assertEquals(1, docs.get(1).index());
        assertEquals("Deployment", ((Map<String, Object>) docs.get(0).resolved()).get("kind"));
        Map<String, Object> svcSpec = (Map<String, Object>) ((Map<String, Object>) docs.get(1).resolved()).get("spec");
        assertEquals(List.of(80L, 443L), svcSpec.get("ports"));
    }
}
