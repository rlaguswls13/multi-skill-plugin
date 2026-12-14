package com.msp.net.mqtt;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class MqttV311PacketCodecTest {

    @Test
    void roundTripsPublishQos1AndRetain() {
        byte[] wire = MqttV311PacketCodec.encodePublish("sensors/temp", 1, true, 42, "23.5".getBytes(StandardCharsets.UTF_8));
        var decoded = MqttV311PacketCodec.decodePublish(wire);
        assertEquals("sensors/temp", decoded.topic());
        assertEquals(1, decoded.qos());
        assertTrue(decoded.retain());
        assertEquals(42, decoded.packetId());
        assertEquals("23.5", new String(decoded.payload(), StandardCharsets.UTF_8));
    }

    @Test
    void encodesConnectAndPingReq() {
        byte[] conn = MqttV311PacketCodec.encodeConnect("client-1", 60, true);
        assertEquals(0x10, conn[0] & 0xff);
        assertArrayEquals(new byte[]{(byte) 0xC0, 0x00}, MqttV311PacketCodec.encodePingReq());
    }

    @Test
    void supportsMultiByteRemainingLength() {
        byte[] large = new byte[300];
        large[0] = 7;
        large[299] = 9;
        var decoded = MqttV311PacketCodec.decodePublish(MqttV311PacketCodec.encodePublish("bulk/data", 0, false, 0, large));
        assertEquals(300, decoded.payload().length);
        assertEquals(9, decoded.payload()[299]);
    }
}
