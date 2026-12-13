package com.msp.text.emoji;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zero-dependency Unicode emoji detector, stripper, and bidirectional
 * {@code emoji <-> :shortcode:} converter with custom shortcode registration.
 * <p>
 * Thread-safe and immutable once constructed. Use {@link #defaults()} or static convenience
 * methods for standard shortcodes, or {@link #builder()} to register domain-specific shortcodes.
 */
public final class EmojiShortcodeCodec {

    private static final int ZWJ = 0x200D;
    private static final int VS16 = 0xFE0F;
    private static final int COMBINING_ENCLOSING_KEYCAP = 0x20E3;

    private static final Pattern SHORTCODE_PATTERN = Pattern.compile(":([a-zA-Z0-9_+\\-]+):");

    private static final EmojiShortcodeCodec DEFAULT_INSTANCE = createDefaultBuilder().build();

    private final Map<String, String> shortcodeToEmoji; // key without colons, lowercased -> emoji
    private final Map<String, String> emojiToShortcode; // exact emoji -> ":name:"
    private final Map<String, String> normalizedEmojiToShortcode; // VS16-stripped emoji -> ":name:"

    private EmojiShortcodeCodec(
            Map<String, String> shortcodeToEmoji,
            Map<String, String> emojiToShortcode,
            Map<String, String> normalizedEmojiToShortcode) {
        this.shortcodeToEmoji = Collections.unmodifiableMap(new LinkedHashMap<>(shortcodeToEmoji));
        this.emojiToShortcode = Collections.unmodifiableMap(new LinkedHashMap<>(emojiToShortcode));
        this.normalizedEmojiToShortcode = Collections.unmodifiableMap(new LinkedHashMap<>(normalizedEmojiToShortcode));
    }

    public static EmojiShortcodeCodec defaults() {
        return DEFAULT_INSTANCE;
    }

    public static Builder builder() {
        return createDefaultBuilder();
    }

    public static Builder emptyBuilder() {
        return new Builder();
    }

    // --- Static convenience methods delegating to defaults() ---

    public static boolean containsEmoji(String text) {
        return DEFAULT_INSTANCE.hasEmoji(text);
    }

    public static int countEmojis(String text) {
        return DEFAULT_INSTANCE.count(text);
    }

    public static List<EmojiMatch> detectEmojis(String text) {
        return DEFAULT_INSTANCE.findEmojis(text);
    }

    public static String strip(String text) {
        return DEFAULT_INSTANCE.stripEmojis(text);
    }

    public static String strip(String text, String replacement) {
        return DEFAULT_INSTANCE.stripEmojis(text, replacement);
    }

    public static String encodeShortcodes(String text) {
        return DEFAULT_INSTANCE.toShortcodes(text);
    }

    public static String decodeShortcodes(String text) {
        return DEFAULT_INSTANCE.fromShortcodes(text);
    }

    // --- Instance API ---

    public boolean hasEmoji(String text) {
        Objects.requireNonNull(text, "text must not be null");
        return !findEmojis(text).isEmpty();
    }

    public int count(String text) {
        return findEmojis(text).size();
    }

    /**
     * Finds all Unicode emoji sequences (including ZWJ sequences, regional indicator flags,
     * skin-tone modifiers, and keycap sequences) in {@code text}.
     */
    public List<EmojiMatch> findEmojis(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty()) {
            return List.of();
        }

        List<EmojiMatch> matches = new ArrayList<>();
        int len = text.length();
        int i = 0;

        while (i < len) {
            int end = matchEmojiAt(text, i);
            if (end > i) {
                String emoji = text.substring(i, end);
                matches.add(new EmojiMatch(emoji, i, end, lookupShortcode(emoji)));
                i = end;
            } else {
                int cp = text.codePointAt(i);
                i += Character.charCount(cp);
            }
        }
        return Collections.unmodifiableList(matches);
    }

    /**
     * Removes all Unicode emojis from {@code text}.
     */
    public String stripEmojis(String text) {
        return stripEmojis(text, "");
    }

    /**
     * Replaces all Unicode emojis in {@code text} with {@code replacement}.
     */
    public String stripEmojis(String text, String replacement) {
        Objects.requireNonNull(text, "text must not be null");
        Objects.requireNonNull(replacement, "replacement must not be null");
        List<EmojiMatch> matches = findEmojis(text);
        if (matches.isEmpty()) {
            return text;
        }

        StringBuilder sb = new StringBuilder(text.length());
        int cursor = 0;
        for (EmojiMatch m : matches) {
            sb.append(text, cursor, m.start());
            sb.append(replacement);
            cursor = m.end();
        }
        sb.append(text, cursor, text.length());
        return sb.toString();
    }

    /**
     * Replaces all known Unicode emojis in {@code text} with their {@code :shortcode:} representation.
     * Unregistered emojis are preserved unchanged.
     */
    public String toShortcodes(String text) {
        Objects.requireNonNull(text, "text must not be null");
        List<EmojiMatch> matches = findEmojis(text);
        if (matches.isEmpty()) {
            return text;
        }

        StringBuilder sb = new StringBuilder(text.length() + matches.size() * 8);
        int cursor = 0;
        for (EmojiMatch m : matches) {
            sb.append(text, cursor, m.start());
            if (m.shortcode() != null) {
                sb.append(m.shortcode());
            } else {
                sb.append(m.emoji());
            }
            cursor = m.end();
        }
        sb.append(text, cursor, text.length());
        return sb.toString();
    }

    /**
     * Replaces all registered {@code :shortcode:} tokens in {@code text} with their Unicode emoji.
     * Unregistered shortcodes are preserved unchanged.
     */
    public String fromShortcodes(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.indexOf(':') < 0) {
            return text;
        }

        Matcher matcher = SHORTCODE_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder(text.length());
        int lastEnd = 0;

        while (matcher.find()) {
            String key = matcher.group(1).toLowerCase(java.util.Locale.ROOT);
            String emoji = shortcodeToEmoji.get(key);
            if (emoji != null) {
                sb.append(text, lastEnd, matcher.start());
                sb.append(emoji);
                lastEnd = matcher.end();
            }
        }
        if (lastEnd == 0) {
            return text;
        }
        sb.append(text, lastEnd, text.length());
        return sb.toString();
    }

    private String lookupShortcode(String emoji) {
        String direct = emojiToShortcode.get(emoji);
        if (direct != null) {
            return direct;
        }
        return normalizedEmojiToShortcode.get(stripVariationSelector(emoji));
    }

    private int matchEmojiAt(String text, int start) {
        int len = text.length();
        int cp = text.codePointAt(start);
        int cpLen = Character.charCount(cp);

        // 1. Keycap sequence: [0-9#*] + optional FE0F + 20E3
        if ((cp >= '0' && cp <= '9') || cp == '#' || cp == '*') {
            int pos = start + cpLen;
            if (pos < len && text.charAt(pos) == VS16) {
                pos++;
            }
            if (pos < len && text.charAt(pos) == COMBINING_ENCLOSING_KEYCAP) {
                return pos + 1;
            }
            return -1;
        }

        // 2. Regional Indicator flag pair: RI + RI
        if (isRegionalIndicator(cp)) {
            int next = start + cpLen;
            if (next < len) {
                int cp2 = text.codePointAt(next);
                if (isRegionalIndicator(cp2)) {
                    return next + Character.charCount(cp2);
                }
            }
            return -1;
        }

        // 3. Standard emoji or registered custom emoji base
        if (!isEmojiBase(cp)) {
            // Check if a registered custom emoji starts here
            for (String registered : emojiToShortcode.keySet()) {
                if (text.startsWith(registered, start)) {
                    return start + registered.length();
                }
            }
            return -1;
        }

        int pos = consumeEmojiUnit(text, start);
        // Consume chained ZWJ emoji sequences (e.g. 👨‍👩‍👧‍👦, 👩‍💻, 🏳️‍🌈)
        while (pos < len && text.charAt(pos) == ZWJ) {
            int afterZwj = pos + 1;
            if (afterZwj < len && isEmojiBase(text.codePointAt(afterZwj))) {
                pos = consumeEmojiUnit(text, afterZwj);
            } else {
                break;
            }
        }
        return pos;
    }

    private int consumeEmojiUnit(String text, int start) {
        int len = text.length();
        int cp = text.codePointAt(start);
        int pos = start + Character.charCount(cp);

        while (pos < len) {
            int nextCp = text.codePointAt(pos);
            if (nextCp == VS16
                    || (nextCp >= 0x1F3FB && nextCp <= 0x1F3FF) // Fitzpatrick skin tone
                    || (nextCp >= 0xE0020 && nextCp <= 0xE007F)) { // tag characters
                pos += Character.charCount(nextCp);
            } else {
                break;
            }
        }
        return pos;
    }

    private static boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }

    private static boolean isEmojiBase(int cp) {
        return (cp >= 0x1F300 && cp <= 0x1F64F) // Misc Symbols & Pictographs, Emoticons
                || (cp >= 0x1F680 && cp <= 0x1F6FF) // Transport & Map
                || (cp >= 0x1F700 && cp <= 0x1F77F) // Alchemical
                || (cp >= 0x1F780 && cp <= 0x1F7FF) // Geometric Shapes Extended
                || (cp >= 0x1F800 && cp <= 0x1F8FF) // Supplemental Arrows-C
                || (cp >= 0x1F900 && cp <= 0x1F9FF) // Supplemental Symbols & Pictographs
                || (cp >= 0x1FA00 && cp <= 0x1FAFF) // Chess & Symbols Extended-A
                || (cp >= 0x2600 && cp <= 0x26FF)   // Misc Symbols (☀, ☁, ⚠, ⚡, ☕, ⚙, etc.)
                || (cp >= 0x2700 && cp <= 0x27BF)   // Dingbats (✅, ❌, ✨, ❤, etc.)
                || (cp >= 0x231A && cp <= 0x231B)   // Watch, Hourglass
                || (cp >= 0x23E9 && cp <= 0x23FA)   // Media controls
                || cp == 0x2139                     // Information source ℹ
                || cp == 0x2B50                     // Star ⭐
                || cp == 0x2B55;                    // Heavy large circle ⭕
    }

    private static String stripVariationSelector(String s) {
        if (s.indexOf(VS16) < 0) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != VS16) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static Builder createDefaultBuilder() {
        return new Builder()
                // Faces & emotions
                .register("smile", "\uD83D\uDE04")
                .register("grin", "\uD83D\uDE01")
                .register("joy", "\uD83D\uDE02")
                .register("wink", "\uD83D\uDE09")
                .register("heart_eyes", "\uD83D\uDE0D")
                .register("thinking", "\uD83E\uDD14")
                .register("sunglasses", "\uD83D\uDE0E")
                .register("cry", "\uD83D\uDE22")
                .register("sob", "\uD83D\uDE2D")
                .register("angry", "\uD83D\uDE20")
                // Gestures
                .register("thumbsup", "\uD83D\uDC4D")
                .registerAlias("+1", "\uD83D\uDC4D")
                .register("thumbsdown", "\uD83D\uDC4E")
                .registerAlias("-1", "\uD83D\uDC4E")
                .register("clap", "\uD83D\uDC4F")
                .register("pray", "\uD83D\uDE4F")
                .register("wave", "\uD83D\uDC4B")
                .register("ok_hand", "\uD83D\uDC4C")
                .register("muscle", "\uD83D\uDCAA")
                // Hearts & celebration
                .register("heart", "\u2764\uFE0F")
                .register("broken_heart", "\uD83D\uDC94")
                .register("sparkles", "\u2728")
                .register("star", "\u2B50")
                .register("fire", "\uD83D\uDD25")
                .register("100", "\uD83D\uDCAF")
                .register("tada", "\uD83C\uDF89")
                .register("trophy", "\uD83C\uDFC6")
                .register("gift", "\uD83C\uDF81")
                .register("crown", "\uD83D\uDC51")
                // Tech & status
                .register("rocket", "\uD83D\uDE80")
                .register("zap", "\u26A1")
                .register("bulb", "\uD83D\uDCA1")
                .register("gear", "\u2699\uFE0F")
                .register("wrench", "\uD83D\uDD27")
                .register("lock", "\uD83D\uDD12")
                .register("key", "\uD83D\uDD11")
                .register("mag", "\uD83D\uDD0D")
                .register("bug", "\uD83D\uDC1B")
                .register("package", "\uD83D\uDCE6")
                .register("check", "\u2705")
                .registerAlias("white_check_mark", "\u2705")
                .register("x", "\u274C")
                .register("warning", "\u26A0\uFE0F")
                .register("info", "\u2139\uFE0F")
                .register("question", "\u2753")
                .register("exclamation", "\u2757")
                .register("no_entry", "\u26D4")
                .register("bell", "\uD83D\uDD14")
                .register("bookmark", "\uD83D\uDD16")
                // Everyday & flags
                .register("coffee", "\u2615")
                .register("pizza", "\uD83C\uDF55")
                .register("beer", "\uD83C\uDF7A")
                .register("sun", "\u2600\uFE0F")
                .register("cloud", "\u2601\uFE0F")
                .register("earth", "\uD83C\uDF0D")
                .register("kr", "\uD83C\uDDF0\uD83C\uDDF7")
                .register("us", "\uD83C\uDDFA\uD83C\uDDF8")
                .register("jp", "\uD83C\uDDEF\uD83C\uDDF5");
    }

    public static final class Builder {
        private final Map<String, String> shortcodeToEmoji = new LinkedHashMap<>();
        private final Map<String, String> emojiToShortcode = new LinkedHashMap<>();
        private final Map<String, String> normalizedEmojiToShortcode = new LinkedHashMap<>();

        /**
         * Registers a bidirectional primary mapping between {@code shortcode} (with or without surrounding colons)
         * and {@code emoji}.
         */
        public Builder register(String shortcode, String emoji) {
            String normalizedName = normalizeShortcodeName(shortcode);
            Objects.requireNonNull(emoji, "emoji must not be null");
            if (emoji.isEmpty()) {
                throw new IllegalArgumentException("emoji must not be empty");
            }
            String canonical = ":" + normalizedName + ":";
            shortcodeToEmoji.put(normalizedName, emoji);
            emojiToShortcode.put(emoji, canonical);
            normalizedEmojiToShortcode.put(stripVariationSelector(emoji), canonical);
            return this;
        }

        /**
         * Registers a one-way shortcode alias that decodes to {@code emoji} without overwriting
         * the emoji's canonical shortcode during {@link EmojiShortcodeCodec#toShortcodes(String)}.
         */
        public Builder registerAlias(String alias, String emoji) {
            String normalizedName = normalizeShortcodeName(alias);
            Objects.requireNonNull(emoji, "emoji must not be null");
            if (emoji.isEmpty()) {
                throw new IllegalArgumentException("emoji must not be empty");
            }
            shortcodeToEmoji.put(normalizedName, emoji);
            return this;
        }

        public EmojiShortcodeCodec build() {
            return new EmojiShortcodeCodec(shortcodeToEmoji, emojiToShortcode, normalizedEmojiToShortcode);
        }

        private static String normalizeShortcodeName(String raw) {
            Objects.requireNonNull(raw, "shortcode must not be null");
            String trimmed = raw.trim();
            if (trimmed.startsWith(":") && trimmed.endsWith(":") && trimmed.length() >= 3) {
                trimmed = trimmed.substring(1, trimmed.length() - 1);
            }
            if (trimmed.isEmpty() || !trimmed.matches("[a-zA-Z0-9_+\\-]+")) {
                throw new IllegalArgumentException("Invalid shortcode name: " + raw);
            }
            return trimmed.toLowerCase(java.util.Locale.ROOT);
        }
    }
}
