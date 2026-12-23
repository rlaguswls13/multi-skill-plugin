package com.msp.text.nato;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NatoPhoneticAlphabetCodecTest {

    @Test
    void encodesAndDecodesCallsign() {
        List<String> words = NatoPhoneticAlphabetCodec.encode("HL 74");
        assertEquals(List.of("Hotel", "Lima", "Seven", "Four"), words);
        assertEquals("HL74", NatoPhoneticAlphabetCodec.decode(words));
    }

    @Test
    void acceptsCommonSpellingAliasesOnDecode() {
        assertEquals("AJX", NatoPhoneticAlphabetCodec.decode(List.of("Alpha", "Juliet", "Xray")));
    }

    @Test
    void rejectsUnsupportedCharactersAndWords() {
        assertThrows(IllegalArgumentException.class, () -> NatoPhoneticAlphabetCodec.encode("A!"));
        assertThrows(IllegalArgumentException.class, () -> NatoPhoneticAlphabetCodec.decode(List.of("Unknown")));
    }
}
