package com.msp.net.syslog5424;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java RFC 5424 Syslog structured message encoder and parser.
 */
public final class SyslogRfc5424Codec {

    public record SyslogMessage(
            int facility,
            int severity,
            int version,
            Instant timestamp,
            String hostname,
            String appName,
            String procId,
            String msgId,
            Map<String, Map<String, String>> structuredData,
            String message
    ) {
        public SyslogMessage {
            if (facility < 0 || facility > 23) throw new IllegalArgumentException("facility 0..23");
            if (severity < 0 || severity > 7) throw new IllegalArgumentException("severity 0..7");
            if (version < 1) throw new IllegalArgumentException("version >= 1");
            Map<String, Map<String, String>> sdCopy = new LinkedHashMap<>();
            if (structuredData != null) {
                structuredData.forEach((id, params) ->
                        sdCopy.put(id, Collections.unmodifiableMap(new LinkedHashMap<>(params))));
            }
            structuredData = Collections.unmodifiableMap(sdCopy);
        }

        public int priority() {
            return facility * 8 + severity;
        }
    }

    private SyslogRfc5424Codec() {
    }

    public static String encode(SyslogMessage msg) {
        Objects.requireNonNull(msg, "msg");
        StringBuilder sb = new StringBuilder();
        sb.append('<').append(msg.priority()).append('>').append(msg.version()).append(' ');
        sb.append(msg.timestamp() == null ? "-" : msg.timestamp().toString()).append(' ');
        sb.append(nilIfBlank(msg.hostname())).append(' ');
        sb.append(nilIfBlank(msg.appName())).append(' ');
        sb.append(nilIfBlank(msg.procId())).append(' ');
        sb.append(nilIfBlank(msg.msgId())).append(' ');

        if (msg.structuredData().isEmpty()) {
            sb.append('-');
        } else {
            for (var sdEntry : msg.structuredData().entrySet()) {
                sb.append('[').append(sdEntry.getKey());
                for (var p : sdEntry.getValue().entrySet()) {
                    sb.append(' ').append(p.getKey()).append("=\"").append(escapeSdValue(p.getValue())).append('"');
                }
                sb.append(']');
            }
        }
        if (msg.message() != null && !msg.message().isEmpty()) {
            sb.append(' ').append(msg.message());
        }
        return sb.toString();
    }

    public static SyslogMessage parse(String line) {
        if (line == null || !line.startsWith("<")) {
            throw new IllegalArgumentException("Invalid RFC 5424 syslog line");
        }
        int closePri = line.indexOf('>');
        if (closePri <= 1) throw new IllegalArgumentException("Missing PRI closing '>'");
        int pri = Integer.parseInt(line.substring(1, closePri));
        int facility = pri / 8;
        int severity = pri % 8;

        int pos = closePri + 1;
        String[] hdr = new String[6];
        for (int i = 0; i < 6; i++) {
            int sp = line.indexOf(' ', pos);
            if (sp < 0) throw new IllegalArgumentException("Truncated RFC 5424 header at field " + i);
            hdr[i] = line.substring(pos, sp);
            pos = sp + 1;
        }
        int version = Integer.parseInt(hdr[0]);
        Instant ts = "-".equals(hdr[1]) ? null : Instant.parse(hdr[1]);
        String hostname = fromNil(hdr[2]);
        String appName = fromNil(hdr[3]);
        String procId = fromNil(hdr[4]);
        String msgId = fromNil(hdr[5]);

        Map<String, Map<String, String>> sd = new LinkedHashMap<>();
        if (pos < line.length() && line.charAt(pos) == '-') {
            pos++;
        } else {
            while (pos < line.length() && line.charAt(pos) == '[') {
                pos++;
                int end = findClosingBracket(line, pos);
                if (end < 0) throw new IllegalArgumentException("Unclosed SD-ELEMENT");
                parseSdElement(line.substring(pos, end), sd);
                pos = end + 1;
            }
        }

        String message = "";
        if (pos < line.length()) {
            if (line.charAt(pos) == ' ') pos++;
            message = line.substring(pos);
        }
        return new SyslogMessage(facility, severity, version, ts, hostname, appName, procId, msgId, sd, message);
    }

    private static void parseSdElement(String body, Map<String, Map<String, String>> out) {
        int sp = body.indexOf(' ');
        if (sp < 0) {
            out.put(body, Map.of());
            return;
        }
        String sdId = body.substring(0, sp);
        Map<String, String> params = new LinkedHashMap<>();
        int i = sp + 1;
        while (i < body.length()) {
            while (i < body.length() && body.charAt(i) == ' ') i++;
            if (i >= body.length()) break;
            int eq = body.indexOf('=', i);
            if (eq < 0 || eq + 1 >= body.length() || body.charAt(eq + 1) != '"') {
                throw new IllegalArgumentException("Malformed SD-PARAM in " + sdId);
            }
            String key = body.substring(i, eq);
            i = eq + 2;
            StringBuilder val = new StringBuilder();
            while (i < body.length()) {
                char c = body.charAt(i++);
                if (c == '\\' && i < body.length()) {
                    val.append(body.charAt(i++));
                } else if (c == '"') {
                    break;
                } else {
                    val.append(c);
                }
            }
            params.put(key, val.toString());
        }
        out.put(sdId, params);
    }

    private static int findClosingBracket(String s, int from) {
        boolean inQuote = false;
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && inQuote && i + 1 < s.length()) {
                i++;
            } else if (c == '"') {
                inQuote = !inQuote;
            } else if (c == ']' && !inQuote) {
                return i;
            }
        }
        return -1;
    }

    private static String escapeSdValue(String v) {
        return v.replace("\\", "\\\\").replace("\"", "\\\"").replace("]", "\\]");
    }

    private static String nilIfBlank(String s) {
        return (s == null || s.isBlank()) ? "-" : s;
    }

    private static String fromNil(String s) {
        return "-".equals(s) ? null : s;
    }
}
