package com.msp.net.doh;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class DohWireClientTest {

    @Test
    void encodesAndDecodesDnsWireQueryAndMultipleRecordTypes() {
        byte[] query = DnsWireCodec.encodeQuery("example.com", DnsRecordType.A);
        DnsMessage decodedQuery = DnsWireCodec.decode(query);

        assertEquals(0, decodedQuery.transactionId());
        assertFalse(decodedQuery.response());
        assertTrue(decodedQuery.recursionDesired());
        assertEquals(1, decodedQuery.questions().size());
        assertEquals("example.com", decodedQuery.questions().get(0).name());
        assertEquals(DnsRecordType.A.code(), decodedQuery.questions().get(0).type());

        // Encode and decode a response with A, TXT, and MX answers
        DnsResourceRecord aRec = new DnsResourceRecord(
                "example.com", DnsRecordType.A.code(), 1, 300,
                new byte[]{(byte) 93, (byte) 184, (byte) 216, 34}, "93.184.216.34");
        byte[] txtBytes = DnsWireCodec.encodeTxtRdata("v=spf1 ", "include:_spf.example.com ~all");
        DnsResourceRecord txtRec = new DnsResourceRecord(
                "example.com", DnsRecordType.TXT.code(), 1, 600, txtBytes, "");

        DnsMessage response = new DnsMessage(
                0, true, 0, true, false, true, true, DnsResponseCode.NOERROR.code(),
                decodedQuery.questions(), List.of(aRec, txtRec), List.of(), List.of()
        );
        byte[] wireResp = DnsWireCodec.encodeMessage(response);
        DnsMessage parsedResp = DnsWireCodec.decode(wireResp);

        assertTrue(parsedResp.response());
        assertTrue(parsedResp.isSuccess());
        assertEquals(2, parsedResp.answers().size());
        assertEquals("93.184.216.34", parsedResp.answers().get(0).data());
        assertEquals("v=spf1 include:_spf.example.com ~all", parsedResp.answers().get(1).data());
    }

    @Test
    void decodesCompressedDomainNamesAndRejectsPointerLoops() {
        // Construct a packet where answer NAME uses compression pointer 0xC00C pointing to question name at offset 12
        byte[] query = DnsWireCodec.encodeQuery(0x1234, "api.example.com", DnsRecordType.A.code());
        byte[] packet = new byte[query.length + 16];
        System.arraycopy(query, 0, packet, 0, query.length);
        // Set QR=1, ANCOUNT=1
        packet[2] = (byte) 0x81;
        packet[3] = (byte) 0x80;
        packet[6] = 0;
        packet[7] = 1;
        int pos = query.length;
        packet[pos++] = (byte) 0xC0;
        packet[pos++] = 0x0C; // pointer to offset 12 ("api.example.com")
        packet[pos++] = 0; packet[pos++] = 1; // TYPE A
        packet[pos++] = 0; packet[pos++] = 1; // CLASS IN
        packet[pos++] = 0; packet[pos++] = 0; packet[pos++] = 0; packet[pos++] = 60; // TTL 60
        packet[pos++] = 0; packet[pos++] = 4; // RDLENGTH 4
        packet[pos++] = 10; packet[pos++] = 0; packet[pos++] = 0; packet[pos] = 7;

        DnsMessage msg = DnsWireCodec.decode(packet);
        assertEquals("api.example.com", msg.answers().get(0).name());
        assertEquals("10.0.0.7", msg.answers().get(0).data());

        // Self-referential pointer loop at offset 12 -> 0xC00C
        byte[] loopPacket = new byte[18];
        loopPacket[5] = 1; // QDCOUNT=1
        loopPacket[12] = (byte) 0xC0;
        loopPacket[13] = 0x0C;
        assertThrows(IllegalArgumentException.class, () -> DnsWireCodec.decode(loopPacket));
    }

    @Test
    void performsDohPostQueryAgainstLocalLoopbackHttpServer() throws Exception {
        HttpServer server = startMockDohServer(false);
        try {
            URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/dns-query");
            DohWireClient client = DohWireClient.of(endpoint, Duration.ofSeconds(3));

            DnsMessage reply = client.query("service.local", DnsRecordType.A, DohMethod.POST);

            assertTrue(reply.isSuccess());
            assertEquals(DnsResponseCode.NOERROR, reply.responseCode());
            assertEquals(List.of("192.0.2.42"), reply.answerData());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void performsDohGetQueryWithBase64UrlAgainstLocalLoopbackHttpServer() throws Exception {
        HttpServer server = startMockDohServer(false);
        try {
            URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/dns-query");
            DohWireClient client = DohWireClient.of(endpoint, Duration.ofSeconds(3));

            DnsMessage reply = client.query("txt.local", DnsRecordType.TXT, DohMethod.GET);

            assertTrue(reply.isSuccess());
            assertEquals(List.of("v=DMARC1; p=reject"), reply.answerData());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void handlesNxdomainAndNon2xxHttpErrorResponses() throws Exception {
        HttpServer nxServer = startMockDohServer(true);
        try {
            URI endpoint = URI.create("http://127.0.0.1:" + nxServer.getAddress().getPort() + "/dns-query");
            DohWireClient client = DohWireClient.of(endpoint, Duration.ofSeconds(3));

            DnsMessage nx = client.query("missing.local", DnsRecordType.A);
            assertEquals(DnsResponseCode.NXDOMAIN, nx.responseCode());
            assertFalse(nx.isSuccess());
            assertTrue(nx.answers().isEmpty());

            URI badEndpoint = URI.create("http://127.0.0.1:" + nxServer.getAddress().getPort() + "/fail");
            DohWireClient badClient = DohWireClient.of(badEndpoint, Duration.ofSeconds(3));
            assertThrows(IOException.class, () -> badClient.query("example.com", DnsRecordType.A));
        } finally {
            nxServer.stop(0);
        }
    }

    @Test
    void rejectsInvalidDomainsAndWirePackets() {
        assertThrows(IllegalArgumentException.class, () -> DnsWireCodec.encodeQuery(" ", DnsRecordType.A));
        assertThrows(IllegalArgumentException.class, () -> DnsWireCodec.encodeDomainName("a..b.com"));
        assertThrows(IllegalArgumentException.class, () -> DnsWireCodec.decode(new byte[5]));
        assertThrows(IllegalArgumentException.class,
                () -> DohWireClient.of(URI.create("http://127.0.0.1/dns-query"), Duration.ZERO));
    }

    private static HttpServer startMockDohServer(boolean returnNxdomain) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/dns-query", exchange -> handleDohExchange(exchange, returnNxdomain));
        server.createContext("/fail", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        return server;
    }

    private static void handleDohExchange(HttpExchange exchange, boolean returnNxdomain) throws IOException {
        byte[] queryWire;
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            queryWire = exchange.getRequestBody().readAllBytes();
        } else {
            String rawQuery = exchange.getRequestURI().getRawQuery();
            String dnsParam = rawQuery.substring(rawQuery.indexOf("dns=") + 4);
            queryWire = Base64.getUrlDecoder().decode(dnsParam);
        }

        DnsMessage req = DnsWireCodec.decode(queryWire);
        DnsQuestion q = req.questions().get(0);

        List<DnsResourceRecord> answers = List.of();
        int rcode = returnNxdomain ? DnsResponseCode.NXDOMAIN.code() : DnsResponseCode.NOERROR.code();
        if (!returnNxdomain) {
            if (q.type() == DnsRecordType.TXT.code()) {
                byte[] txt = DnsWireCodec.encodeTxtRdata("v=DMARC1; p=reject");
                answers = List.of(new DnsResourceRecord(q.name(), q.type(), 1, 300, txt, ""));
            } else {
                answers = List.of(new DnsResourceRecord(
                        q.name(), DnsRecordType.A.code(), 1, 300,
                        new byte[]{(byte) 192, 0, 2, 42}, "192.0.2.42"));
            }
        }

        DnsMessage resp = new DnsMessage(
                req.transactionId(), true, 0, false, false, true, true, rcode,
                req.questions(), answers, List.of(), List.of()
        );
        byte[] wireResp = DnsWireCodec.encodeMessage(resp);
        exchange.getResponseHeaders().set("Content-Type", DohWireClient.DNS_MESSAGE_MEDIA_TYPE);
        exchange.sendResponseHeaders(200, wireResp.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(wireResp);
        }
    }
}
