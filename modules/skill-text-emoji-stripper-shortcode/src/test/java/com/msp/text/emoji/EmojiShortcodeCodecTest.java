package com.msp.text.emoji;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmojiShortcodeCodecTest {

    @Test
    void detectsCountsAndStripsCommonAndCompoundEmojis() {
        String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"; // 👨‍👩‍👧
        String text = "Deploy \uD83D\uDE80 ready! " + family + " \uD83C\uDDF0\uD83C\uDDF7 1\uFE0F\u20E3";

        assertTrue(EmojiShortcodeCodec.containsEmoji(text));
        assertEquals(4, EmojiShortcodeCodec.countEmojis(text));

        List<EmojiMatch> matches = EmojiShortcodeCodec.detectEmojis(text);
        assertEquals("\uD83D\uDE80", matches.get(0).emoji());
        assertEquals(":rocket:", matches.get(0).shortcode());
        assertEquals(family, matches.get(1).emoji());
        assertEquals("\uD83C\uDDF0\uD83C\uDDF7", matches.get(2).emoji());
        assertEquals(":kr:", matches.get(2).shortcode());

        assertEquals("Deploy  ready!   ", EmojiShortcodeCodec.strip(text));
        assertEquals("Deploy [E] ready! [E] [E] [E]", EmojiShortcodeCodec.strip(text, "[E]"));
    }

    @Test
    void convertsEmojisToShortcodesAndBack() {
        String input = "Build \u2705 passed \uD83D\uDD25 \uD83D\uDE80 \u2764\uFE0F \uD83D\uDC4D \u26A0\uFE0F";
        String encoded = EmojiShortcodeCodec.encodeShortcodes(input);
        assertEquals("Build :check: passed :fire: :rocket: :heart: :thumbsup: :warning:", encoded);
        assertEquals(input, EmojiShortcodeCodec.decodeShortcodes(encoded));
    }

    @Test
    void handlesVariationSelectorOptionalFormsAndAliases() {
        // Without FE0F variation selector
        assertEquals("Love :heart: and :warning:", EmojiShortcodeCodec.encodeShortcodes("Love \u2764 and \u26A0"));
        // Aliases decode to the same emoji
        assertEquals("\uD83D\uDC4D \u2705", EmojiShortcodeCodec.decodeShortcodes(":+1: :white_check_mark:"));
        // Unknown shortcodes remain intact
        assertEquals("Keep :not_a_real_emoji: untouched", EmojiShortcodeCodec.decodeShortcodes("Keep :not_a_real_emoji: untouched"));
    }

    @Test
    void supportsCustomShortcodeRegistration() {
        EmojiShortcodeCodec custom = EmojiShortcodeCodec.builder()
                .register(":msp_plugin:", "\uD83E\uDDE9") // 🧩
                .registerAlias("puzzle", "\uD83E\uDDE9")
                .build();

        assertEquals("Loaded :msp_plugin: :rocket:", custom.toShortcodes("Loaded \uD83E\uDDE9 \uD83D\uDE80"));
        assertEquals("Loaded \uD83E\uDDE9 \uD83E\uDDE9", custom.fromShortcodes("Loaded :msp_plugin: :puzzle:"));
    }

    @Test
    void preservesPlainTextWithoutEmojis() {
        String plain = "Hello, 한글 12345 #tag *bold*";
        assertFalse(EmojiShortcodeCodec.containsEmoji(plain));
        assertEquals(0, EmojiShortcodeCodec.countEmojis(plain));
        assertEquals(plain, EmojiShortcodeCodec.strip(plain));
        assertEquals(plain, EmojiShortcodeCodec.encodeShortcodes(plain));
        assertEquals(plain, EmojiShortcodeCodec.decodeShortcodes(plain));
    }

    @Test
    void validatesNullAndInvalidCustomRegistrations() {
        assertThrows(NullPointerException.class, () -> EmojiShortcodeCodec.strip(null));
        assertThrows(NullPointerException.class, () -> EmojiShortcodeCodec.encodeShortcodes(null));
        assertThrows(IllegalArgumentException.class, () -> EmojiShortcodeCodec.builder().register("bad name!", "\uD83D\uDE80"));
        assertThrows(IllegalArgumentException.class, () -> EmojiShortcodeCodec.builder().register("empty", ""));
    }
}
