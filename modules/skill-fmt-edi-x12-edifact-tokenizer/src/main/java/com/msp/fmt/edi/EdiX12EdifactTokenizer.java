package com.msp.fmt.edi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * EDI X12 and UN/EDIFACT segment and element tokenizer supporting release characters.
 */
public final class EdiX12EdifactTokenizer {

    public enum Standard { X12, EDIFACT }

    public record EdiSegment(String tag, List<String> elements) {
    }

    private EdiX12EdifactTokenizer() {
    }

    public static List<EdiSegment> tokenize(String payload, Standard standard) {
        Objects.requireNonNull(payload, "payload must not be null");
        Objects.requireNonNull(standard, "standard must not be null");
        if (standard == Standard.X12) {
            return tokenize(payload, '~', '*', '\0');
        }
        return tokenize(payload, '\'', '+', '?');
    }

    public static List<EdiSegment> tokenize(String payload, char segmentTerminator, char elementSeparator, char releaseChar) {
        Objects.requireNonNull(payload, "payload must not be null");
        List<EdiSegment> segments = new ArrayList<>();
        List<String> currentElements = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        boolean escaped = false;

        for (int i = 0; i < payload.length(); i++) {
            char c = payload.charAt(i);
            if (escaped) {
                buf.append(c);
                escaped = false;
                continue;
            }
            if (releaseChar != '\0' && c == releaseChar) {
                escaped = true;
                continue;
            }
            if (c == segmentTerminator) {
                currentElements.add(buf.toString().trim());
                buf.setLength(0);
                flushSegment(currentElements, segments);
                currentElements.clear();
            } else if (c == elementSeparator) {
                currentElements.add(buf.toString().trim());
                buf.setLength(0);
            } else if (c != '\r' && c != '\n') {
                buf.append(c);
            }
        }
        if (buf.length() > 0 || !currentElements.isEmpty()) {
            currentElements.add(buf.toString().trim());
            flushSegment(currentElements, segments);
        }
        return List.copyOf(segments);
    }

    private static void flushSegment(List<String> elems, List<EdiSegment> out) {
        if (elems.isEmpty() || elems.get(0).isEmpty()) return;
        String tag = elems.get(0);
        List<String> rest = elems.size() > 1 ? List.copyOf(elems.subList(1, elems.size())) : List.of();
        out.add(new EdiSegment(tag, rest));
    }
}
