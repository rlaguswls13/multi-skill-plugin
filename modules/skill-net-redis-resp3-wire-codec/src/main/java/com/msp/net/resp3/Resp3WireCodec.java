package com.msp.net.resp3;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 Redis RESP2/RESP3 wire protocol encoder and decoder supporting
 * Simple Strings (+), Errors (-), Integers (:), Bulk Strings ($), Arrays (*),
 * Nulls (_), Booleans (#), Doubles (,), and Maps (%).
 */
public final class Resp3WireCodec {

    public sealed interface RespValue permits SimpleString, RespError, RespInt, BulkString, RespNull, RespBool, RespDouble, RespArray, RespMap {}

    public record SimpleString(String value) implements RespValue {}
    public record RespError(String message) implements RespValue {}
    public record RespInt(long value) implements RespValue {}
    public record BulkString(String value) implements RespValue {}
    public record RespNull() implements RespValue {}
    public record RespBool(boolean value) implements RespValue {}
    public record RespDouble(double value) implements RespValue {}
    public record RespArray(List<RespValue> elements) implements RespValue {
        public RespArray { elements = List.copyOf(elements); }
    }
    public record RespMap(Map<RespValue, RespValue> entries) implements RespValue {
        public RespMap { entries = Map.copyOf(entries); }
    }

    private Resp3WireCodec() {}

    public static byte[] encodeCommand(String... args) {
        List<RespValue> list = new ArrayList<>(args.length);
        for (String a : args) list.add(new BulkString(a));
        return encode(new RespArray(list));
    }

    public static byte[] encode(RespValue value) {
        Objects.requireNonNull(value, "value");
        StringBuilder sb = new StringBuilder();
        writeValue(value, sb);
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void writeValue(RespValue val, StringBuilder sb) {
        switch (val) {
            case SimpleString s -> sb.append('+').append(s.value()).append("\r\n");
            case RespError e -> sb.append('-').append(e.message()).append("\r\n");
            case RespInt n -> sb.append(':').append(n.value()).append("\r\n");
            case BulkString b -> {
                byte[] bytes = b.value().getBytes(StandardCharsets.UTF_8);
                sb.append('$').append(bytes.length).append("\r\n").append(b.value()).append("\r\n");
            }
            case RespNull ignored -> sb.append("_\r\n");
            case RespBool b -> sb.append('#').append(b.value() ? 't' : 'f').append("\r\n");
            case RespDouble d -> sb.append(',').append(d.value()).append("\r\n");
            case RespArray a -> {
                sb.append('*').append(a.elements().size()).append("\r\n");
                for (RespValue el : a.elements()) writeValue(el, sb);
            }
            case RespMap m -> {
                sb.append('%').append(m.entries().size()).append("\r\n");
                for (Map.Entry<RespValue, RespValue> e : m.entries().entrySet()) {
                    writeValue(e.getKey(), sb);
                    writeValue(e.getValue(), sb);
                }
            }
        }
    }

    public static RespValue decode(byte[] data) {
        Objects.requireNonNull(data, "data");
        Decoder d = new Decoder(data);
        return d.readValue();
    }

    private static final class Decoder {
        private final byte[] buf;
        private int pos;

        Decoder(byte[] buf) { this.buf = buf; }

        RespValue readValue() {
            if (pos >= buf.length) throw new IllegalArgumentException("Unexpected EOF in RESP stream");
            byte prefix = buf[pos++];
            return switch (prefix) {
                case '+' -> new SimpleString(readLine());
                case '-' -> new RespError(readLine());
                case ':' -> new RespInt(Long.parseLong(readLine()));
                case '_' -> { readLine(); yield new RespNull(); }
                case '#' -> new RespBool("t".equals(readLine()));
                case ',' -> new RespDouble(Double.parseDouble(readLine()));
                case '$' -> {
                    int len = Integer.parseInt(readLine());
                    if (len < 0) yield new RespNull();
                    if (pos + len + 2 > buf.length) throw new IllegalArgumentException("Truncated bulk string");
                    String s = new String(buf, pos, len, StandardCharsets.UTF_8);
                    pos += len + 2;
                    yield new BulkString(s);
                }
                case '*' -> {
                    int count = Integer.parseInt(readLine());
                    if (count < 0) yield new RespNull();
                    List<RespValue> els = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) els.add(readValue());
                    yield new RespArray(els);
                }
                case '%' -> {
                    int count = Integer.parseInt(readLine());
                    Map<RespValue, RespValue> map = new LinkedHashMap<>();
                    for (int i = 0; i < count; i++) map.put(readValue(), readValue());
                    yield new RespMap(map);
                }
                default -> throw new IllegalArgumentException("Unknown RESP type prefix: " + (char) prefix);
            };
        }

        private String readLine() {
            int start = pos;
            while (pos < buf.length - 1) {
                if (buf[pos] == '\r' && buf[pos + 1] == '\n') {
                    String line = new String(buf, start, pos - start, StandardCharsets.UTF_8);
                    pos += 2;
                    return line;
                }
                pos++;
            }
            throw new IllegalArgumentException("Missing CRLF in RESP stream");
        }
    }
}
