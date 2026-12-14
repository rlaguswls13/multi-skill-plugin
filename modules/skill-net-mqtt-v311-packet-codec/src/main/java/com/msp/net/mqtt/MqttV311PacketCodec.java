package com.msp.net.mqtt;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java 21 MQTT v3.1.1 control packet wire codec for {@code CONNECT}, {@code PUBLISH} (QoS 0/1/2),
 * and {@code PINGREQ}/{@code PINGRESP} with variable-length Remaining Length encoding.
 */
public final class MqttV311PacketCodec {

    public static final int TYPE_CONNECT = 1;
    public static final int TYPE_PUBLISH = 3;
    public static final int TYPE_PINGREQ = 12;

    public record PublishPacket(String topic, int qos, boolean retain, int packetId, byte[] payload) {
        public PublishPacket {
            Objects.requireNonNull(topic, "topic");
            payload = payload.clone();
        }
    }

    private MqttV311PacketCodec() {}

    public static byte[] encodeConnect(String clientId, int keepAliveSeconds, boolean cleanSession) {
        Objects.requireNonNull(clientId, "clientId");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeUtf8(body, "MQTT");
        body.write(0x04); // Protocol level 4 = MQTT 3.1.1
        body.write(cleanSession ? 0x02 : 0x00);
        body.write((keepAliveSeconds >> 8) & 0xff);
        body.write(keepAliveSeconds & 0xff);
        writeUtf8(body, clientId);
        return wrapPacket((TYPE_CONNECT << 4), body.toByteArray());
    }

    public static byte[] encodePublish(String topic, int qos, boolean retain, int packetId, byte[] payload) {
        Objects.requireNonNull(topic, "topic");
        Objects.requireNonNull(payload, "payload");
        if (qos < 0 || qos > 2) throw new IllegalArgumentException("QoS must be 0, 1, or 2");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeUtf8(body, topic);
        if (qos > 0) {
            body.write((packetId >> 8) & 0xff);
            body.write(packetId & 0xff);
        }
        body.writeBytes(payload);
        int header = (TYPE_PUBLISH << 4) | ((qos & 0x03) << 1) | (retain ? 1 : 0);
        return wrapPacket(header, body.toByteArray());
    }

    public static PublishPacket decodePublish(byte[] packet) {
        Objects.requireNonNull(packet, "packet");
        if (packet.length < 4) throw new IllegalArgumentException("Truncated MQTT packet");
        int header = packet[0] & 0xff;
        if ((header >> 4) != TYPE_PUBLISH) throw new IllegalArgumentException("Not a PUBLISH packet");
        int qos = (header >> 1) & 0x03;
        boolean retain = (header & 0x01) != 0;

        int multiplier = 1;
        int remaining = 0;
        int pos = 1;
        while (true) {
            if (pos >= packet.length) throw new IllegalArgumentException("Truncated remaining length");
            int encoded = packet[pos++] & 0xff;
            remaining += (encoded & 0x7f) * multiplier;
            if ((encoded & 0x80) == 0) break;
            multiplier *= 128;
            if (multiplier > 128 * 128 * 128) throw new IllegalArgumentException("Malformed remaining length");
        }
        int end = pos + remaining;
        if (end > packet.length) throw new IllegalArgumentException("Packet payload shorter than remaining length");

        int topicLen = ((packet[pos] & 0xff) << 8) | (packet[pos + 1] & 0xff);
        pos += 2;
        String topic = new String(packet, pos, topicLen, StandardCharsets.UTF_8);
        pos += topicLen;
        int packetId = 0;
        if (qos > 0) {
            packetId = ((packet[pos] & 0xff) << 8) | (packet[pos + 1] & 0xff);
            pos += 2;
        }
        byte[] payload = new byte[end - pos];
        System.arraycopy(packet, pos, payload, 0, payload.length);
        return new PublishPacket(topic, qos, retain, packetId, payload);
    }

    public static byte[] encodePingReq() {
        return new byte[]{(byte) (TYPE_PINGREQ << 4), 0x00};
    }

    private static byte[] wrapPacket(int fixedHeader, byte[] body) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(fixedHeader);
        int len = body.length;
        do {
            int digit = len % 128;
            len /= 128;
            if (len > 0) digit |= 0x80;
            out.write(digit);
        } while (len > 0);
        out.writeBytes(body);
        return out.toByteArray();
    }

    private static void writeUtf8(ByteArrayOutputStream out, String s) {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        out.write((bytes.length >> 8) & 0xff);
        out.write(bytes.length & 0xff);
        out.writeBytes(bytes);
    }
}
