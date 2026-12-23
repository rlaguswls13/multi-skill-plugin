package com.msp.text.morseext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Extended International Morse code codec supporting alphanumerics, punctuation,
 * procedural signs ({@code <SOS>}, {@code <AR>}, {@code <SK>}, {@code <BT>}), and dot-unit timing.
 */
public final class ExtendedMorseProsignCodec {

    private static final Map<String, String> ENCODE = new HashMap<>();
    private static final Map<String, String> DECODE = new HashMap<>();

    static {
        String[][] pairs = {
                {"A", ".-"}, {"B", "-..."}, {"C", "-.-."}, {"D", "-.."}, {"E", "."}, {"F", "..-."},
                {"G", "--."}, {"H", "...."}, {"I", ".."}, {"J", ".---"}, {"K", "-.-"}, {"L", ".-.."},
                {"M", "--"}, {"N", "-."}, {"O", "---"}, {"P", ".--."}, {"Q", "--.-"}, {"R", ".-."},
                {"S", "..."}, {"T", "-"}, {"U", "..-"}, {"V", "...-"}, {"W", ".--"}, {"X", "-..-"},
                {"Y", "-.--"}, {"Z", "--.."},
                {"0", "-----"}, {"1", ".----"}, {"2", "..---"}, {"3", "...--"}, {"4", "....-"},
                {"5", "....."}, {"6", "-...."}, {"7", "--..."}, {"8", "---.."}, {"9", "----."},
                {".", ".-.-.-"}, {",", "--..--"}, {"?", "..--.."}, {"/", "-..-."}, {"@", ".--.-."},
                {"<SOS>", "...---..."}, {"<AR>", ".-.-."}, {"<SK>", "...-.-"}, {"<BT>", "-...-"}
        };
        for (String[] p : pairs) {
            ENCODE.put(p[0], p[1]);
            DECODE.put(p[1], p[0]);
        }
    }

    private ExtendedMorseProsignCodec() {
    }

    public static String encode(String text) {
        Objects.requireNonNull(text, "text must not be null");
        String upper = text.trim().toUpperCase(Locale.ROOT);
        if (upper.isEmpty()) return "";
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < upper.length()) {
            char c = upper.charAt(i);
            if (Character.isWhitespace(c)) {
                if (!out.isEmpty() && !"/".equals(out.get(out.size() - 1))) {
                    out.add("/");
                }
                i++;
                continue;
            }
            if (c == '<') {
                int end = upper.indexOf('>', i);
                if (end > i) {
                    String prosign = upper.substring(i, end + 1);
                    String code = ENCODE.get(prosign);
                    if (code != null) {
                        out.add(code);
                        i = end + 1;
                        continue;
                    }
                }
            }
            String code = ENCODE.get(String.valueOf(c));
            if (code == null) {
                throw new IllegalArgumentException("Unsupported Morse character: " + c);
            }
            out.add(code);
            i++;
        }
        return String.join(" ", out);
    }

    public static String decode(String morse) {
        Objects.requireNonNull(morse, "morse must not be null");
        String trimmed = morse.trim();
        if (trimmed.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String token : trimmed.split("\\s+")) {
            if ("/".equals(token)) {
                sb.append(' ');
            } else {
                String sym = DECODE.get(token);
                if (sym == null) {
                    throw new IllegalArgumentException("Unknown Morse sequence: " + token);
                }
                sb.append(sym);
            }
        }
        return sb.toString();
    }

    public static int totalTimingUnits(String morse) {
        Objects.requireNonNull(morse, "morse must not be null");
        String trimmed = morse.trim();
        if (trimmed.isEmpty()) return 0;
        String[] tokens = trimmed.split("\\s+");
        int units = 0;
        for (int t = 0; t < tokens.length; t++) {
            String tok = tokens[t];
            if ("/".equals(tok)) {
                units += 7;
                continue;
            }
            for (int i = 0; i < tok.length(); i++) {
                units += (tok.charAt(i) == '-') ? 3 : 1;
                if (i + 1 < tok.length()) units += 1; // intra-character gap
            }
            if (t + 1 < tokens.length && !"/".equals(tokens[t + 1])) {
                units += 3; // inter-character gap
            }
        }
        return units;
    }
}
