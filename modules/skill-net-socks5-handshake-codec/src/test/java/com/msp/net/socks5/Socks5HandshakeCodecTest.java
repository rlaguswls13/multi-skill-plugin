package com.msp.net.socks5;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Socks5HandshakeCodecTest {

    @Test
    void encodesGreetingAndDecodesSelection() {
        byte[] greeting = Socks5HandshakeCodec.encodeGreeting(Socks5HandshakeCodec.AUTH_NONE, Socks5HandshakeCodec.AUTH_USERPASS);
        assertArrayEquals(new byte[]{0x05, 0x02, 0x00, 0x02}, greeting);

        var sel = Socks5HandshakeCodec.decodeMethodSelection(new byte[]{0x05, 0x00});
        assertEquals(Socks5HandshakeCodec.AUTH_NONE, sel.selectedMethod());
    }

    @Test
    void roundTripsDomainConnectRequest() {
        byte[] req = Socks5HandshakeCodec.encodeConnectRequest("api.example.com", 443);
        var decoded = Socks5HandshakeCodec.decodeConnectRequest(req);
        assertEquals(Socks5HandshakeCodec.CMD_CONNECT, decoded.command());
        assertEquals(Socks5HandshakeCodec.ATYP_DOMAIN, decoded.addressType());
        assertEquals("api.example.com", decoded.host());
        assertEquals(443, decoded.port());
    }

    @Test
    void decodesIpv4AndRejectsInvalidFrames() {
        byte[] ipv4Req = new byte[]{0x05, 0x01, 0x00, 0x01, 127, 0, 0, 1, 0x00, 0x50};
        var decoded = Socks5HandshakeCodec.decodeConnectRequest(ipv4Req);
        assertEquals("127.0.0.1", decoded.host());
        assertEquals(80, decoded.port());
        assertThrows(IllegalArgumentException.class, () -> Socks5HandshakeCodec.encodeConnectRequest("a.com", 0));
    }
}
