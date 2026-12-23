package com.msp.text.pluralize;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnglishPluralizerTest {

    @Test
    void pluralizesStandardAndIrregularNounsPreservingCase() {
        assertEquals("cities", EnglishPluralizer.pluralize("city"));
        assertEquals("Boxes", EnglishPluralizer.pluralize("Box"));
        assertEquals("CHILDREN", EnglishPluralizer.pluralize("CHILD"));
        assertEquals("sheep", EnglishPluralizer.pluralize("sheep"));
    }

    @Test
    void singularizesStandardAndIrregularNouns() {
        assertEquals("city", EnglishPluralizer.singularize("cities"));
        assertEquals("box", EnglishPluralizer.singularize("boxes"));
        assertEquals("person", EnglishPluralizer.singularize("people"));
        assertEquals("leaf", EnglishPluralizer.singularize("leaves"));
    }

    @Test
    void handlesEmptyInputGracefully() {
        assertEquals("", EnglishPluralizer.pluralize(""));
        assertEquals("", EnglishPluralizer.singularize(null));
    }
}
