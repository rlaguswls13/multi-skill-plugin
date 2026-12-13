package com.msp.net.doh;

import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java 21 RFC 1035 binary DNS wire-format encoder and decoder with
 * name-compression pointer support and loop protection.
 */
public final class DnsWireCodec {

    private static final int HEADER_SIZE = 12;
    private static final int MAX_POINTER_JUMPS = 16;

    private DnsWireCodec() {
    }

    /**
     * Encodes a standard recursive DNS query with Transaction ID = 0 (recommended by RFC 8484 §4.1 for HTTP caching).
     */
    public static byte[] encodeQuery(String domain, DnsRecordType type) {
        Objects.requireNonNull(type, "type must not be null");
        return encodeQuery(0, domain, type.code());
    }

    /**
     * Encodes a recursive DNS query for the specified transaction ID, domain, and QTYPE.
     */
    public static byte[] encodeQuery(int transactionId, String domain, int recordType) {
        if (transactionId < 0 || transactionId > 0xFFFF) {
            throw new IllegalArgumentException("transactionId must be uint16: " + transactionId);
        }
        if (recordType < 0 || recordType > 0xFFFF) {
            throw new IllegalArgumentException("recordType must be uint16: " + recordType);
        }
        byte[] encodedName = encodeDomainName(domain);

        ByteArrayOutputStream out = new ByteArrayOutputStream(HEADER_SIZE + encodedName.length + 4);
        // Header (12 bytes)
        writeUint16(out, transactionId);
        writeUint16(out, 0x0100); // QR=0, Opcode=0, RD=1
        writeUint16(out, 1);      // QDCOUNT=1
        writeUint16(out, 0);      // ANCOUNT=0
        writeUint16(out, 0);      // NSCOUNT=0
        writeUint16(out, 0);      // ARCOUNT=0
        // Question
        out.writeBytes(encodedName);
        writeUint16(out, recordType);
        writeUint16(out, DnsQuestion.CLASS_IN);
        return out.toByteArray();
    }

    /**
     * Encodes a {@link DnsMessage} into RFC 1035 wire bytes.
     */
    public static byte[] encodeMessage(DnsMessage message) {
        Objects.requireNonNull(message, "message must not be null");
        ByteArrayOutputStream out = new ByteArrayOutputStream(128);

        int flags = 0;
        if (message.response()) flags |= 0x8000;
        flags |= (message.opcode() & 0x0F) << 11;
        if (message.authoritative()) flags |= 0x0400;
        if (message.truncated()) flags |= 0x0200;
        if (message.recursionDesired()) flags |= 0x0100;
        if (message.recursionAvailable()) flags |= 0x0080;
        flags |= (message.rcode() & 0x0F);

        writeUint16(out, message.transactionId() & 0xFFFF);
        writeUint16(out, flags);
        writeUint16(out, message.questions().size());
        writeUint16(out, message.answers().size());
        writeUint16(out, message.authorities().size());
        writeUint16(out, message.additionals().size());

        for (DnsQuestion q : message.questions()) {
            out.writeBytes(encodeDomainName(q.name()));
            writeUint16(out, q.type());
            writeUint16(out, q.qclass());
        }
        writeRecords(out, message.answers());
        writeRecords(out, message.authorities());
        writeRecords(out, message.additionals());
        return out.toByteArray();
    }

    /**
     * Decodes a raw RFC 1035 DNS wire packet into a {@link DnsMessage}.
     */
    public static DnsMessage decode(byte[] wireData) {
        Objects.requireNonNull(wireData, "wireData must not be null");
        if (wireData.length < HEADER_SIZE) {
            throw new IllegalArgumentException("DNS wire packet too short: " + wireData.length + " bytes");
        }

        int txId = readUint16(wireData, 0);
        int flags = readUint16(wireData, 2);
        int qdCount = readUint16(wireData, 4);
        int anCount = readUint16(wireData, 6);
        int nsCount = readUint16(wireData, 8);
        int arCount = readUint16(wireData, 10);

        boolean response = (flags & 0x8000) != 0;
        int opcode = (flags >>> 11) & 0x0F;
        boolean aa = (flags & 0x0400) != 0;
        boolean tc = (flags & 0x0200) != 0;
        boolean rd = (flags & 0x0100) != 0;
        boolean ra = (flags & 0x0080) != 0;
        int rcode = flags & 0x0F;

        int[] offset = {HEADER_SIZE};
        List<DnsQuestion> questions = new ArrayList<>(qdCount);
        for (int i = 0; i < qdCount; i++) {
            String name = readDomainName(wireData, offset);
            ensureRemaining(wireData, offset[0], 4);
            int qtype = readUint16(wireData, offset[0]);
            int qclass = readUint16(wireData, offset[0] + 2);
            offset[0] += 4;
            questions.add(new DnsQuestion(name, qtype, qclass));
        }

        List<DnsResourceRecord> answers = readRecords(wireData, offset, anCount);
        List<DnsResourceRecord> authorities = readRecords(wireData, offset, nsCount);
        List<DnsResourceRecord> additionals = readRecords(wireData, offset, arCount);

        return new DnsMessage(
                txId, response, opcode, aa, tc, rd, ra, rcode,
                questions, answers, authorities, additionals
        );
    }

    /**
     * Helper to encode a DNS domain name into length-prefixed wire labels terminated with {@code 0x00}.
     */
    public static byte[] encodeDomainName(String domain) {
        if (domain == null || domain.isBlank()) {
            throw new IllegalArgumentException("domain must not be null or blank");
        }
        String trimmed = domain.trim();
        if (".".equals(trimmed)) {
            return new byte[]{0};
        }
        if (trimmed.endsWith(".")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        String[] labels = trimmed.split("\\.", -1);
        ByteArrayOutputStream out = new ByteArrayOutputStream(trimmed.length() + 2);
        int totalWireLength = 1; // root null byte
        for (String label : labels) {
            byte[] bytes = label.getBytes(StandardCharsets.US_ASCII);
            if (bytes.length == 0 || bytes.length > 63) {
                throw new IllegalArgumentException("Invalid DNS label length (" + bytes.length + "): '" + label + "'");
            }
            totalWireLength += 1 + bytes.length;
            if (totalWireLength > 255) {
                throw new IllegalArgumentException("DNS domain exceeds maximum wire length of 255 bytes: " + domain);
            }
            out.write(bytes.length);
            out.writeBytes(bytes);
        }
        out.write(0);
        return out.toByteArray();
    }

    /**
     * Helper to encode TXT record RDATA (each string prefixed by its 1-byte length).
     */
    public static byte[] encodeTxtRdata(String... chunks) {
        Objects.requireNonNull(chunks, "chunks must not be null");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (String chunk : chunks) {
            byte[] bytes = chunk.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > 255) {
                throw new IllegalArgumentException("TXT character-string chunk exceeds 255 bytes");
            }
            out.write(bytes.length);
            out.writeBytes(bytes);
        }
        return out.toByteArray();
    }

    private static void writeRecords(ByteArrayOutputStream out, List<DnsResourceRecord> records) {
        for (DnsResourceRecord rr : records) {
            out.writeBytes(encodeDomainName(rr.name()));
            writeUint16(out, rr.type());
            writeUint16(out, rr.rclass());
            writeUint32(out, rr.ttl());
            byte[] rdata = rr.rdata();
            writeUint16(out, rdata.length);
            out.writeBytes(rdata);
        }
    }

    private static List<DnsResourceRecord> readRecords(byte[] wire, int[] offset, int count) {
        List<DnsResourceRecord> records = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String name = readDomainName(wire, offset);
            ensureRemaining(wire, offset[0], 10);
            int type = readUint16(wire, offset[0]);
            int rclass = readUint16(wire, offset[0] + 2);
            long ttl = readUint32(wire, offset[0] + 4);
            int rdLength = readUint16(wire, offset[0] + 8);
            offset[0] += 10;

            ensureRemaining(wire, offset[0], rdLength);
            int rdataStart = offset[0];
            byte[] rdata = new byte[rdLength];
            System.arraycopy(wire, rdataStart, rdata, 0, rdLength);
            offset[0] += rdLength;

            String decoded = decodeRdata(wire, rdataStart, rdLength, type, rdata);
            records.add(new DnsResourceRecord(name, type, rclass, ttl, rdata, decoded));
        }
        return records;
    }

    private static String decodeRdata(byte[] wire, int rdataStart, int rdLength, int type, byte[] rdata) {
        if (type == DnsRecordType.A.code() && rdLength == 4) {
            return (rdata[0] & 0xFF) + "." + (rdata[1] & 0xFF) + "."
                    + (rdata[2] & 0xFF) + "." + (rdata[3] & 0xFF);
        }
        if (type == DnsRecordType.AAAA.code() && rdLength == 16) {
            try {
                return InetAddress.getByAddress(rdata).getHostAddress();
            } catch (UnknownHostException ignored) {
                return toHex(rdata);
            }
        }
        if (type == DnsRecordType.CNAME.code()
                || type == DnsRecordType.NS.code()
                || type == DnsRecordType.PTR.code()) {
            int[] pos = {rdataStart};
            return readDomainName(wire, pos);
        }
        if (type == DnsRecordType.MX.code() && rdLength >= 3) {
            int preference = readUint16(wire, rdataStart);
            int[] pos = {rdataStart + 2};
            String exchange = readDomainName(wire, pos);
            return preference + " " + exchange;
        }
        if (type == DnsRecordType.TXT.code()) {
            StringBuilder sb = new StringBuilder();
            int idx = 0;
            while (idx < rdata.length) {
                int len = rdata[idx++] & 0xFF;
                if (idx + len > rdata.length) {
                    throw new IllegalArgumentException("Truncated TXT RDATA chunk");
                }
                sb.append(new String(rdata, idx, len, StandardCharsets.UTF_8));
                idx += len;
            }
            return sb.toString();
        }
        return toHex(rdata);
    }

    private static String readDomainName(byte[] wire, int[] offset) {
        StringBuilder name = new StringBuilder();
        int pos = offset[0];
        boolean jumped = false;
        int jumps = 0;

        while (true) {
            if (pos >= wire.length) {
                throw new IllegalArgumentException("Truncated DNS domain name at offset " + pos);
            }
            int len = wire[pos] & 0xFF;
            if (len == 0) {
                if (!jumped) {
                    offset[0] = pos + 1;
                }
                break;
            }
            if ((len & 0xC0) == 0xC0) {
                if (pos + 1 >= wire.length) {
                    throw new IllegalArgumentException("Truncated DNS compression pointer at offset " + pos);
                }
                int pointer = ((len & 0x3F) << 8) | (wire[pos + 1] & 0xFF);
                if (pointer >= wire.length) {
                    throw new IllegalArgumentException("DNS compression pointer out of bounds: " + pointer);
                }
                if (!jumped) {
                    offset[0] = pos + 2;
                    jumped = true;
                }
                pos = pointer;
                if (++jumps > MAX_POINTER_JUMPS) {
                    throw new IllegalArgumentException("DNS compression pointer loop detected");
                }
            } else if ((len & 0xC0) != 0) {
                throw new IllegalArgumentException("Invalid DNS label length bits: 0x" + Integer.toHexString(len));
            } else {
                pos++;
                if (pos + len > wire.length) {
                    throw new IllegalArgumentException("Truncated DNS label at offset " + pos);
                }
                if (name.length() > 0) {
                    name.append('.');
                }
                name.append(new String(wire, pos, len, StandardCharsets.US_ASCII));
                pos += len;
                if (!jumped) {
                    offset[0] = pos;
                }
            }
        }
        return name.isEmpty() ? "." : name.toString();
    }

    private static void ensureRemaining(byte[] wire, int offset, int needed) {
        if (offset + needed > wire.length) {
            throw new IllegalArgumentException(
                    "Truncated DNS packet: need " + needed + " bytes at offset " + offset + ", length=" + wire.length);
        }
    }

    private static int readUint16(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    private static long readUint32(byte[] data, int offset) {
        return ((long) (data[offset] & 0xFF) << 24)
                | ((long) (data[offset + 1] & 0xFF) << 16)
                | ((long) (data[offset + 2] & 0xFF) << 8)
                | ((long) (data[offset + 3] & 0xFF));
    }

    private static void writeUint16(ByteArrayOutputStream out, int value) {
        out.write((value >>> 8) & 0xFF);
        out.write(value & 0xFF);
    }

    private static void writeUint32(ByteArrayOutputStream out, long value) {
        out.write((int) ((value >>> 24) & 0xFF));
        out.write((int) ((value >>> 16) & 0xFF));
        out.write((int) ((value >>> 8) & 0xFF));
        out.write((int) (value & 0xFF));
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.ROOT, "%02X", b & 0xFF));
        }
        return sb.toString();
    }
}
