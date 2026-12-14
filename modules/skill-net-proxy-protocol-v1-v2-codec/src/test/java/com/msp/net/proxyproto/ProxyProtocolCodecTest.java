package com.msp.net.proxyproto;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ProxyProtocolCodecTest {

    @Test
    void encodesAndDecodesV1Tcp4Header() {
        var h = new ProxyProtocolCodec.ProxyHeader(1, ProxyProtocolCodec.Protocol.TCP4,
                "192.0.2.1", "198.51.100.2", 56324, 443);
        String line = ProxyProtocolCodec.encodeV1(h);
        assertEquals("PROXY TCP4 192.0.2.1 198.51.100.2 56324 443\r\n", line);
        assertTrue(ProxyProtocolCodec.isV1Header(line.getBytes(StandardCharsets.US_ASCII)));
        assertEquals(h, ProxyProtocolCodec.decodeV1(line));
    }

    @Test
    void encodesAndDecodesV1Unknown() {
        var h = new ProxyProtocolCodec.ProxyHeader(1, ProxyProtocolCodec.Protocol.UNKNOWN, null, null, 0, 0);
        String line = ProxyProtocolCodec.encodeV1(h);
        assertEquals("PROXY UNKNOWN\r\n", line);
        assertEquals(ProxyProtocolCodec.Protocol.UNKNOWN, ProxyProtocolCodec.decodeV1(line).protocol());
    }

    @Test
    void encodesAndDecodesV2Tcp4BinaryHeader() {
        var h = new ProxyProtocolCodec.ProxyHeader(2, ProxyProtocolCodec.Protocol.TCP4,
                "10.0.0.5", "10.0.0.10", 41234, 8443);
        byte[] bin = ProxyProtocolCodec.encodeV2(h);
        assertEquals(28, bin.length);
        assertTrue(ProxyProtocolCodec.isV2Header(bin));
        assertEquals(h, ProxyProtocolCodec.decodeV2(bin));
    }

    @Test
    void encodesAndDecodesV2Tcp6BinaryHeader() {
        var h = new ProxyProtocolCodec.ProxyHeader(2, ProxyProtocolCodec.Protocol.TCP6,
                "2001:db8:0:0:0:0:0:1", "2001:db8:0:0:0:0:0:2", 50000, 443);
        byte[] bin = ProxyProtocolCodec.encodeV2(h);
        assertEquals(52, bin.length);
        ProxyProtocolCodec.ProxyHeader decoded = ProxyProtocolCodec.decodeV2(bin);
        assertEquals(ProxyProtocolCodec.Protocol.TCP6, decoded.protocol());
        assertEquals(50000, decoded.sourcePort());
        assertEquals(443, decoded.destinationPort());
    }

    @Test
    void rejectsCorruptedV1OrV2Signatures() {
        assertThrows(IllegalArgumentException.class, () -> ProxyProtocolCodec.decodeV1("GET / HTTP/1.1\r\n"));
        assertThrows(IllegalArgumentException.class, () -> ProxyProtocolCodec.decodeV2(new byte[16]));
    }
}
