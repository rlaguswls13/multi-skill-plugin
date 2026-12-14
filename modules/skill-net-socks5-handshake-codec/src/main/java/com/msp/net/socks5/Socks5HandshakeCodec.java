package com.msp.net.socks5;

import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java 21 RFC 1928 SOCKS5 wire protocol codec for method greeting, selection,
 * and CONNECT/BIND/UDP_ASSOCIATE request/reply frames.
 */
public final class Socks5HandshakeCodec {

    public static final byte VERSION = 0x05;
    public static final byte AUTH_NONE = 0x00;
    public static final byte AUTH_USERPASS = 0x02;
    public static final byte CMD_CONNECT = 0x01;
    public static final byte ATYP_IPV4 = 0x01;
    public static final byte ATYP_DOMAIN = 0x03;
    public static final byte ATYP_IPV6 = 0x04;

    public record ConnectRequest(byte command, byte addressType, String host, int port) {}

    public record MethodSelection(byte version, byte selectedMethod) {}

    private Socks5HandshakeCodec() {}

    public static byte[] encodeGreeting(byte... methods) {
        Objects.requireNonNull(methods, "methods");
        if (methods.length == 0 || methods.length > 255) {
            throw new IllegalArgumentException("methods length must be 1..255");
        }
        byte[] out = new byte[2 + methods.length];
        out[0] = VERSION;
        out[1] = (byte) methods.length;
        System.arraycopy(methods, 0, out, 2, methods.length);
        return out;
    }

    public static MethodSelection decodeMethodSelection(byte[] data) {
        Objects.requireNonNull(data, "data");
        if (data.length < 2 || data[0] != VERSION) {
            throw new IllegalArgumentException("Invalid SOCKS5 method selection");
        }
        return new MethodSelection(data[0], data[1]);
    }

    public static byte[] encodeConnectRequest(String host, int port) {
        Objects.requireNonNull(host, "host");
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port: " + port);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(VERSION);
        out.write(CMD_CONNECT);
        out.write(0x00); // RSV
        byte[] domain = host.getBytes(StandardCharsets.US_ASCII);
        if (domain.length == 0 || domain.length > 255) {
            throw new IllegalArgumentException("Domain length must be 1..255");
        }
        out.write(ATYP_DOMAIN);
        out.write(domain.length);
        out.writeBytes(domain);
        out.write((port >> 8) & 0xff);
        out.write(port & 0xff);
        return out.toByteArray();
    }

    public static ConnectRequest decodeConnectRequest(byte[] frame) {
        Objects.requireNonNull(frame, "frame");
        if (frame.length < 7 || frame[0] != VERSION) {
            throw new IllegalArgumentException("Invalid SOCKS5 request frame");
        }
        byte cmd = frame[1];
        byte atyp = frame[3];
        String host;
        int portOffset;
        if (atyp == ATYP_DOMAIN) {
            int len = frame[4] & 0xff;
            if (frame.length < 5 + len + 2) throw new IllegalArgumentException("Truncated domain");
            host = new String(frame, 5, len, StandardCharsets.US_ASCII);
            portOffset = 5 + len;
        } else if (atyp == ATYP_IPV4) {
            if (frame.length < 10) throw new IllegalArgumentException("Truncated IPv4");
            byte[] ip = new byte[4];
            System.arraycopy(frame, 4, ip, 0, 4);
            host = toIp(ip);
            portOffset = 8;
        } else if (atyp == ATYP_IPV6) {
            if (frame.length < 22) throw new IllegalArgumentException("Truncated IPv6");
            byte[] ip = new byte[16];
            System.arraycopy(frame, 4, ip, 0, 16);
            host = toIp(ip);
            portOffset = 20;
        } else {
            throw new IllegalArgumentException("Unsupported ATYP: " + atyp);
        }
        int port = ((frame[portOffset] & 0xff) << 8) | (frame[portOffset + 1] & 0xff);
        return new ConnectRequest(cmd, atyp, host, port);
    }

    private static String toIp(byte[] raw) {
        try {
            return InetAddress.getByAddress(raw).getHostAddress();
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException(e);
        }
    }
}
