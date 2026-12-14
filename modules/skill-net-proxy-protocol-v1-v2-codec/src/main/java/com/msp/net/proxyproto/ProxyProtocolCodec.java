package com.msp.net.proxyproto;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * HAProxy PROXY Protocol v1 (human-readable) &amp; v2 (binary) encoder/decoder (Pure Java 21).
 */
public final class ProxyProtocolCodec {

    public static final byte[] V2_SIGNATURE = {
            0x0D, 0x0A, 0x0D, 0x0A, 0x00, 0x0D, 0x0A, 0x51, 0x55, 0x49, 0x54, 0x0A
    };

    public enum Protocol {
        TCP4, TCP6, UNKNOWN
    }

    public record ProxyHeader(int version, Protocol protocol, String sourceAddress, String destinationAddress,
                              int sourcePort, int destinationPort) {
        public ProxyHeader {
            Objects.requireNonNull(protocol, "protocol");
        }
    }

    private ProxyProtocolCodec() {
    }

    public static String encodeV1(ProxyHeader header) {
        Objects.requireNonNull(header, "header");
        if (header.protocol() == Protocol.UNKNOWN) {
            return "PROXY UNKNOWN\r\n";
        }
        return String.format("PROXY %s %s %s %d %d\r\n",
                header.protocol().name(),
                header.sourceAddress(),
                header.destinationAddress(),
                header.sourcePort(),
                header.destinationPort());
    }

    public static ProxyHeader decodeV1(String headerLine) {
        Objects.requireNonNull(headerLine, "headerLine");
        String trimmed = headerLine.replace("\r\n", "").trim();
        if (!trimmed.startsWith("PROXY ")) {
            throw new IllegalArgumentException("Missing PROXY v1 prefix");
        }
        String[] parts = trimmed.split(" ");
        if (parts.length == 2 && "UNKNOWN".equals(parts[1])) {
            return new ProxyHeader(1, Protocol.UNKNOWN, null, null, 0, 0);
        }
        if (parts.length != 6) {
            throw new IllegalArgumentException("Invalid PROXY v1 header format: " + trimmed);
        }
        Protocol proto = Protocol.valueOf(parts[1]);
        int srcPort = Integer.parseInt(parts[4]);
        int dstPort = Integer.parseInt(parts[5]);
        return new ProxyHeader(1, proto, parts[2], parts[3], srcPort, dstPort);
    }

    public static byte[] encodeV2(ProxyHeader header) {
        Objects.requireNonNull(header, "header");
        if (header.protocol() == Protocol.UNKNOWN) {
            ByteBuffer buf = ByteBuffer.allocate(16);
            buf.put(V2_SIGNATURE);
            buf.put((byte) 0x20); // v2 + LOCAL
            buf.put((byte) 0x00); // UNSPEC
            buf.putShort((short) 0);
            return buf.array();
        }
        try {
            InetAddress src = InetAddress.getByName(header.sourceAddress());
            InetAddress dst = InetAddress.getByName(header.destinationAddress());
            if (header.protocol() == Protocol.TCP4 && src instanceof Inet4Address && dst instanceof Inet4Address) {
                ByteBuffer buf = ByteBuffer.allocate(16 + 12);
                buf.put(V2_SIGNATURE);
                buf.put((byte) 0x21); // v2 + PROXY
                buf.put((byte) 0x11); // AF_INET + STREAM
                buf.putShort((short) 12);
                buf.put(src.getAddress());
                buf.put(dst.getAddress());
                buf.putShort((short) header.sourcePort());
                buf.putShort((short) header.destinationPort());
                return buf.array();
            } else if (header.protocol() == Protocol.TCP6 && src instanceof Inet6Address && dst instanceof Inet6Address) {
                ByteBuffer buf = ByteBuffer.allocate(16 + 36);
                buf.put(V2_SIGNATURE);
                buf.put((byte) 0x21); // v2 + PROXY
                buf.put((byte) 0x21); // AF_INET6 + STREAM
                buf.putShort((short) 36);
                buf.put(src.getAddress());
                buf.put(dst.getAddress());
                buf.putShort((short) header.sourcePort());
                buf.putShort((short) header.destinationPort());
                return buf.array();
            }
            throw new IllegalArgumentException("Address family mismatch for protocol " + header.protocol());
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Invalid IP address in ProxyHeader", e);
        }
    }

    public static ProxyHeader decodeV2(byte[] raw) {
        Objects.requireNonNull(raw, "raw");
        if (raw.length < 16 || !Arrays.equals(raw, 0, 12, V2_SIGNATURE, 0, 12)) {
            throw new IllegalArgumentException("Invalid PROXY v2 binary signature");
        }
        int verCmd = raw[12] & 0xFF;
        if ((verCmd >>> 4) != 2) {
            throw new IllegalArgumentException("Unsupported PROXY v2 version nibble");
        }
        int famProto = raw[13] & 0xFF;
        int len = ((raw[14] & 0xFF) << 8) | (raw[15] & 0xFF);
        if (raw.length < 16 + len) {
            throw new IllegalArgumentException("Truncated PROXY v2 payload");
        }
        if ((verCmd & 0x0F) == 0 || famProto == 0) {
            return new ProxyHeader(2, Protocol.UNKNOWN, null, null, 0, 0);
        }
        try {
            if (famProto == 0x11 && len >= 12) {
                String src = InetAddress.getByAddress(Arrays.copyOfRange(raw, 16, 20)).getHostAddress();
                String dst = InetAddress.getByAddress(Arrays.copyOfRange(raw, 20, 24)).getHostAddress();
                int srcPort = ((raw[24] & 0xFF) << 8) | (raw[25] & 0xFF);
                int dstPort = ((raw[26] & 0xFF) << 8) | (raw[27] & 0xFF);
                return new ProxyHeader(2, Protocol.TCP4, src, dst, srcPort, dstPort);
            }
            if (famProto == 0x21 && len >= 36) {
                String src = InetAddress.getByAddress(Arrays.copyOfRange(raw, 16, 32)).getHostAddress();
                String dst = InetAddress.getByAddress(Arrays.copyOfRange(raw, 32, 48)).getHostAddress();
                int srcPort = ((raw[48] & 0xFF) << 8) | (raw[49] & 0xFF);
                int dstPort = ((raw[50] & 0xFF) << 8) | (raw[51] & 0xFF);
                return new ProxyHeader(2, Protocol.TCP6, src, dst, srcPort, dstPort);
            }
            throw new IllegalArgumentException("Unsupported PROXY v2 family/protocol: 0x" + Integer.toHexString(famProto));
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Failed to decode IP bytes", e);
        }
    }

    public static boolean isV2Header(byte[] prefix) {
        return prefix != null && prefix.length >= 12 && Arrays.equals(prefix, 0, 12, V2_SIGNATURE, 0, 12);
    }

    public static boolean isV1Header(byte[] prefix) {
        return prefix != null && prefix.length >= 6
                && "PROXY ".equals(new String(prefix, 0, 6, StandardCharsets.US_ASCII));
    }
}
