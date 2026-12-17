package com.msp.fmt.proto3;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java lightweight Proto3 schema parser.
 * Extracts syntax version, package name, message blocks, and field descriptors (label, type, name, tag).
 */
public final class Proto3ParserLite {

    public record ProtoField(String label, String type, String name, int tag) {}

    public record ProtoMessage(String name, List<ProtoField> fields) {}

    public record ProtoFile(String syntax, String packageName, List<ProtoMessage> messages) {}

    private static final Pattern SYNTAX_PAT = Pattern.compile("syntax\\s*=\\s*\"([^\"]+)\"\\s*;");
    private static final Pattern PKG_PAT = Pattern.compile("package\\s+([\\w.]+)\\s*;");
    private static final Pattern MSG_PAT = Pattern.compile("message\\s+(\\w+)\\s*\\{([^}]*)\\}");
    private static final Pattern FIELD_PAT = Pattern.compile(
            "^\\s*(?:(repeated|optional)\\s+)?([\\w.<>,\\s]+?)\\s+(\\w+)\\s*=\\s*(\\d+)\\s*(?:\\[[^]]*])?\\s*;");

    private Proto3ParserLite() {
    }

    public static ProtoFile parse(String protoSource) {
        if (protoSource == null || protoSource.isBlank()) {
            throw new IllegalArgumentException("protoSource must not be blank");
        }
        String cleaned = protoSource.replaceAll("//[^\\r\\n]*", "");
        String syntax = matchGroup(SYNTAX_PAT, cleaned);
        String pkg = matchGroup(PKG_PAT, cleaned);

        List<ProtoMessage> messages = new ArrayList<>();
        Matcher mm = MSG_PAT.matcher(cleaned);
        while (mm.find()) {
            String msgName = mm.group(1);
            String body = mm.group(2);
            List<ProtoField> fields = new ArrayList<>();
            for (String line : body.split("\\R")) {
                Matcher fm = FIELD_PAT.matcher(line);
                if (fm.find()) {
                    String label = fm.group(1) == null ? "singular" : fm.group(1);
                    String type = fm.group(2).trim();
                    String name = fm.group(3);
                    int tag = Integer.parseInt(fm.group(4));
                    fields.add(new ProtoField(label, type, name, tag));
                }
            }
            messages.add(new ProtoMessage(msgName, List.copyOf(fields)));
        }
        return new ProtoFile(syntax, pkg, List.copyOf(messages));
    }

    private static String matchGroup(Pattern p, String text) {
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1) : null;
    }
}
